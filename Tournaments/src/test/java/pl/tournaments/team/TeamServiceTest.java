package pl.tournaments.team;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import pl.tournaments.team.dto.CreateTeamRequest;
import pl.tournaments.team.dto.TeamResponse;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.AppUserRepository;
import pl.tournaments.user.Role;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static pl.tournaments.TestData.assertStatus;
import static pl.tournaments.TestData.team;
import static pl.tournaments.TestData.user;

@ExtendWith(MockitoExtension.class)
@DisplayName("TeamService")
class TeamServiceTest {

    private static final Long TEAM_ID = 10L;
    private static final Long CAPTAIN_ID = 1L;
    private static final Long PLAYER_ID = 2L;
    private static final Long OTHER_ID = 3L;

    @Mock
    private TeamRepo repoTeam;
    @Mock
    private AppUserRepository repoUser;
    @InjectMocks
    private TeamService service;

    private final AppUser captain = user(CAPTAIN_ID, "kapitan", Role.PLAYER_ORGANIZER);
    private final AppUser player = user(PLAYER_ID, "gracz", Role.PLAYER_ORGANIZER);

    /** Drużyna z kapitanem jako jedynym członkiem, tak jak po create(). */
    private Team teamWithCaptain() {
        Team team = team(TEAM_ID, "Orły", captain);
        team.getMembers().add(captain);
        return team;
    }

    // ---------- create ----------

    @Test
    @DisplayName("create: tworzy drużynę, kapitan jest też członkiem")
    void create_ok() {
        when(repoTeam.existsByName("Orły")).thenReturn(false);
        when(repoUser.findById(CAPTAIN_ID)).thenReturn(Optional.of(captain));

        TeamResponse response = service.create(new CreateTeamRequest("Orły"), CAPTAIN_ID);

        assertThat(response.name()).isEqualTo("Orły");
        assertThat(response.captainId()).isEqualTo(CAPTAIN_ID);
        assertThat(response.captainNickname()).isEqualTo("kapitan");
        assertThat(response.members()).containsExactly("kapitan");
        verify(repoTeam).save(any(Team.class));
    }

    @Test
    @DisplayName("create: zajęta nazwa -> 409, nic nie zapisuje")
    void create_duplicateName_conflict() {
        when(repoTeam.existsByName("Orły")).thenReturn(true);

        assertStatus(() -> service.create(new CreateTeamRequest("Orły"), CAPTAIN_ID), HttpStatus.CONFLICT);

        verify(repoTeam, never()).save(any());
        verifyNoInteractions(repoUser);
    }

    @Test
    @DisplayName("create: nieistniejący kapitan -> 404, nic nie zapisuje")
    void create_captainNotFound() {
        when(repoTeam.existsByName("Orły")).thenReturn(false);
        when(repoUser.findById(CAPTAIN_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.create(new CreateTeamRequest("Orły"), CAPTAIN_ID), HttpStatus.NOT_FOUND);

        verify(repoTeam, never()).save(any());
    }

    // ---------- getById / findAll ----------

    @Test
    @DisplayName("getById: zwraca dane drużyny")
    void getById_ok() {
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(teamWithCaptain()));

        TeamResponse response = service.getById(TEAM_ID);

        assertThat(response.id()).isEqualTo(TEAM_ID);
        assertThat(response.name()).isEqualTo("Orły");
        assertThat(response.members()).containsExactly("kapitan");
    }

    @Test
    @DisplayName("getById: brak drużyny -> 404")
    void getById_notFound() {
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.getById(TEAM_ID), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("findAll: mapuje wszystkie drużyny")
    void findAll_returnsAll() {
        Team second = team(11L, "Sokoły", player);
        when(repoTeam.findAll()).thenReturn(List.of(teamWithCaptain(), second));

        List<TeamResponse> result = service.findAll();

        assertThat(result).extracting(TeamResponse::name).containsExactly("Orły", "Sokoły");
    }

    @Test
    @DisplayName("findAll: brak drużyn -> pusta lista")
    void findAll_empty() {
        when(repoTeam.findAll()).thenReturn(List.of());

        assertThat(service.findAll()).isEmpty();
    }

    // ---------- addMember ----------

    @Test
    @DisplayName("addMember: kapitan dodaje gracza")
    void addMember_ok() {
        Team team = teamWithCaptain();
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));
        when(repoTeam.isRegisteredInOrganizersTournament(TEAM_ID, PLAYER_ID)).thenReturn(false);
        when(repoUser.findById(PLAYER_ID)).thenReturn(Optional.of(player));

        TeamResponse response = service.addMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID);

        assertThat(response.members()).containsExactlyInAnyOrder("kapitan", "gracz");
        assertThat(team.getMembers()).contains(player);
    }

    @Test
    @DisplayName("addMember: brak drużyny -> 404")
    void addMember_teamNotFound() {
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.addMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("addMember: wywołujący nie jest kapitanem -> 403")
    void addMember_notCaptain_forbidden() {
        Team team = teamWithCaptain();
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));

        assertStatus(() -> service.addMember(TEAM_ID, PLAYER_ID, OTHER_ID), HttpStatus.FORBIDDEN);

        assertThat(team.getMembers()).containsExactly(captain);
    }

    @Test
    @DisplayName("addMember: drużyna bez kapitana -> 403")
    void addMember_teamWithoutCaptain_forbidden() {
        Team team = team(TEAM_ID, "Bez kapitana", null);
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));

        assertStatus(() -> service.addMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("addMember: organizer turnieju, do którego zapisana jest drużyna -> 403")
    void addMember_organizerOfRegisteredTournament_forbidden() {
        Team team = teamWithCaptain();
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));
        when(repoTeam.isRegisteredInOrganizersTournament(TEAM_ID, PLAYER_ID)).thenReturn(true);

        assertStatus(() -> service.addMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.FORBIDDEN);

        assertThat(team.getMembers()).containsExactly(captain);
        verifyNoInteractions(repoUser);
    }

    @Test
    @DisplayName("addMember: nieistniejący gracz -> 404")
    void addMember_userNotFound() {
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(teamWithCaptain()));
        when(repoTeam.isRegisteredInOrganizersTournament(TEAM_ID, PLAYER_ID)).thenReturn(false);
        when(repoUser.findById(PLAYER_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.addMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("addMember: gracz już jest w drużynie -> 409")
    void addMember_alreadyMember_conflict() {
        Team team = teamWithCaptain();
        team.getMembers().add(player);
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));
        when(repoTeam.isRegisteredInOrganizersTournament(TEAM_ID, PLAYER_ID)).thenReturn(false);
        when(repoUser.findById(PLAYER_ID)).thenReturn(Optional.of(player));

        assertStatus(() -> service.addMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.CONFLICT);

        assertThat(team.getMembers()).hasSize(2);
    }

    // ---------- removeMember ----------

    @Test
    @DisplayName("removeMember: kapitan usuwa gracza")
    void removeMember_ok() {
        Team team = teamWithCaptain();
        team.getMembers().add(player);
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));
        when(repoUser.findById(PLAYER_ID)).thenReturn(Optional.of(player));

        TeamResponse response = service.removeMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID);

        assertThat(response.members()).containsExactly("kapitan");
        assertThat(team.getMembers()).doesNotContain(player);
    }

    @Test
    @DisplayName("removeMember: brak drużyny -> 404")
    void removeMember_teamNotFound() {
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.removeMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("removeMember: wywołujący nie jest kapitanem -> 403")
    void removeMember_notCaptain_forbidden() {
        Team team = teamWithCaptain();
        team.getMembers().add(player);
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));

        assertStatus(() -> service.removeMember(TEAM_ID, PLAYER_ID, PLAYER_ID), HttpStatus.FORBIDDEN);

        assertThat(team.getMembers()).contains(player);
    }

    @Test
    @DisplayName("removeMember: nie można usunąć kapitana -> 409")
    void removeMember_captain_conflict() {
        Team team = teamWithCaptain();
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(team));

        assertStatus(() -> service.removeMember(TEAM_ID, CAPTAIN_ID, CAPTAIN_ID), HttpStatus.CONFLICT);

        assertThat(team.getMembers()).contains(captain);
    }

    @Test
    @DisplayName("removeMember: gracza nie ma w drużynie -> 404")
    void removeMember_notInTeam() {
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(teamWithCaptain()));
        when(repoUser.findById(PLAYER_ID)).thenReturn(Optional.of(player));

        assertStatus(() -> service.removeMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("removeMember: nieistniejący gracz -> 404")
    void removeMember_userNotFound() {
        when(repoTeam.findById(TEAM_ID)).thenReturn(Optional.of(teamWithCaptain()));
        when(repoUser.findById(PLAYER_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.removeMember(TEAM_ID, PLAYER_ID, CAPTAIN_ID), HttpStatus.NOT_FOUND);
    }
}
