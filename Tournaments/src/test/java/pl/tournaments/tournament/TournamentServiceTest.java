package pl.tournaments.tournament;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import pl.tournaments.team.Team;
import pl.tournaments.tournament.dto.CreateTournamentRequest;
import pl.tournaments.tournament.dto.TournamentResponse;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.AppUserRepository;
import pl.tournaments.user.Role;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static pl.tournaments.TestData.assertStatus;
import static pl.tournaments.TestData.participantOfTeam;
import static pl.tournaments.TestData.participantOfUser;
import static pl.tournaments.TestData.team;
import static pl.tournaments.TestData.tournament;
import static pl.tournaments.TestData.user;

@ExtendWith(MockitoExtension.class)
@DisplayName("TournamentService")
class TournamentServiceTest {

    private static final Long TOURNAMENT_ID = 5L;
    private static final Long ORGANIZER_ID = 1L;

    @Mock
    private TournamentRepository tournaments;
    @Mock
    private ParticipantRepo participants;
    @Mock
    private AppUserRepository users;
    @Mock
    private BracketService bracketService;
    @InjectMocks
    private TournamentService service;

    private final AppUser organizer = user(ORGANIZER_ID, "organizator", Role.PLAYER_ORGANIZER);

    private CreateTournamentRequest request() {
        return new CreateTournamentRequest("Puchar", LocalDate.of(2027, 3, 1), "Gliwice",
                TournamentType.INDIVIDUAL, 8, TournamentOpenness.OPEN);
    }

    // ---------- create ----------

    @Test
    @DisplayName("create: organizator tworzy turniej w statusie DRAFT")
    void create_organizer_ok() {
        when(users.findById(ORGANIZER_ID)).thenReturn(Optional.of(organizer));
        when(tournaments.save(any(Tournament.class))).thenAnswer(inv -> inv.getArgument(0));

        TournamentResponse response = service.create(request(), ORGANIZER_ID);

        ArgumentCaptor<Tournament> saved = ArgumentCaptor.forClass(Tournament.class);
        verify(tournaments).save(saved.capture());
        assertThat(saved.getValue().getOrganizer()).isSameAs(organizer);
        assertThat(saved.getValue().getStatus()).isEqualTo(TournamentStatus.DRAFT);
        assertThat(response.name()).isEqualTo("Puchar");
        assertThat(response.organizer()).isEqualTo("organizator");
        assertThat(response.type()).isEqualTo("INDIVIDUAL");
        assertThat(response.status()).isEqualTo("DRAFT");
        assertThat(response.maxParticipants()).isEqualTo(8);
        assertThat(response.location()).isEqualTo("Gliwice");
        assertThat(response.openness()).isEqualTo(TournamentOpenness.OPEN);
    }

    @Test
    @DisplayName("create: administrator może tworzyć turnieje")
    void create_admin_ok() {
        AppUser admin = user(2L, "admin", Role.ADMIN);
        when(users.findById(2L)).thenReturn(Optional.of(admin));
        when(tournaments.save(any(Tournament.class))).thenAnswer(inv -> inv.getArgument(0));

        TournamentResponse response = service.create(request(), 2L);

        assertThat(response.organizer()).isEqualTo("admin");
    }

    @Test
    @DisplayName("create: obserwator nie może tworzyć turniejów -> 403")
    void create_observer_forbidden() {
        AppUser observer = user(3L, "obserwator", Role.OBSERVER);
        when(users.findById(3L)).thenReturn(Optional.of(observer));

        assertStatus(() -> service.create(request(), 3L), HttpStatus.FORBIDDEN);

        verify(tournaments, never()).save(any());
    }

    @Test
    @DisplayName("create: nieistniejący organizator -> 404")
    void create_userNotFound() {
        when(users.findById(ORGANIZER_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.create(request(), ORGANIZER_ID), HttpStatus.NOT_FOUND);

        verify(tournaments, never()).save(any());
    }

    // ---------- openRegistration ----------

    @Test
    @DisplayName("openRegistration: DRAFT przechodzi w REGISTRATION")
    void openRegistration_ok() {
        Tournament t = tournament(TOURNAMENT_ID, organizer, TournamentStatus.DRAFT);
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.of(t));

        service.openRegistration(TOURNAMENT_ID);

        assertThat(t.getStatus()).isEqualTo(TournamentStatus.REGISTRATION);
    }

    @Test
    @DisplayName("openRegistration: brak turnieju -> 404")
    void openRegistration_notFound() {
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.openRegistration(TOURNAMENT_ID), HttpStatus.NOT_FOUND);
    }

    @ParameterizedTest(name = "status {0} -> 400")
    @EnumSource(value = TournamentStatus.class, names = {"REGISTRATION", "IN_PROGRESS", "FINISHED"})
    @DisplayName("openRegistration: status inny niż DRAFT jest odrzucany")
    void openRegistration_wrongStatus(TournamentStatus status) {
        Tournament t = tournament(TOURNAMENT_ID, organizer, status);
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.of(t));

        assertStatus(() -> service.openRegistration(TOURNAMENT_ID), HttpStatus.BAD_REQUEST);

        assertThat(t.getStatus()).isEqualTo(status);
    }

    // ---------- start ----------

    @Test
    @DisplayName("start: turniej w REGISTRATION generuje drabinkę")
    void start_ok() {
        Tournament t = tournament(TOURNAMENT_ID, organizer, TournamentStatus.REGISTRATION);
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.of(t));

        service.start(TOURNAMENT_ID);

        verify(bracketService).generate(t);
    }

    @Test
    @DisplayName("start: brak turnieju -> 404, drabinka nie jest generowana")
    void start_notFound() {
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.start(TOURNAMENT_ID), HttpStatus.NOT_FOUND);

        verifyNoInteractions(bracketService);
    }

    @ParameterizedTest(name = "status {0} -> 400")
    @EnumSource(value = TournamentStatus.class, names = {"DRAFT", "IN_PROGRESS", "FINISHED"})
    @DisplayName("start: status inny niż REGISTRATION jest odrzucany")
    void start_wrongStatus(TournamentStatus status) {
        Tournament t = tournament(TOURNAMENT_ID, organizer, status);
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.of(t));

        assertStatus(() -> service.start(TOURNAMENT_ID), HttpStatus.BAD_REQUEST);

        verifyNoInteractions(bracketService);
    }

    @Test
    @DisplayName("start: błąd generowania drabinki (za mało uczestników) przechodzi do wywołującego")
    void start_bracketFailurePropagates() {
        Tournament t = tournament(TOURNAMENT_ID, organizer, TournamentStatus.REGISTRATION);
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.of(t));
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "za mało uczestników"))
                .when(bracketService).generate(t);

        Throwable thrown = catchThrowable(() -> service.start(TOURNAMENT_ID));

        assertThat(thrown).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) thrown).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(t.getStatus()).isEqualTo(TournamentStatus.REGISTRATION);
    }

    // ---------- delete ----------

    @Test
    @DisplayName("delete: usuwa istniejący turniej")
    void delete_ok() {
        Tournament t = tournament(TOURNAMENT_ID, organizer, TournamentStatus.DRAFT);
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.of(t));

        service.delete(TOURNAMENT_ID);

        verify(tournaments).delete(t);
    }

    @Test
    @DisplayName("delete: brak turnieju -> 404, nic nie usuwa")
    void delete_notFound() {
        when(tournaments.findById(TOURNAMENT_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.delete(TOURNAMENT_ID), HttpStatus.NOT_FOUND);

        verify(tournaments, never()).delete(any());
    }

    // ---------- listy ----------

    @Test
    @DisplayName("findAll: zwraca turnieje w kolejności z repozytorium")
    void findAll_ok() {
        Tournament a = tournament(2L, organizer, TournamentStatus.DRAFT);
        Tournament b = tournament(1L, organizer, TournamentStatus.FINISHED);
        when(tournaments.findAllByOrderByIdDesc()).thenReturn(List.of(a, b));

        List<TournamentResponse> result = service.findAll();

        assertThat(result).extracting(TournamentResponse::id).containsExactly(2L, 1L);
        assertThat(result).extracting(TournamentResponse::status).containsExactly("DRAFT", "FINISHED");
    }

    @Test
    @DisplayName("findAll: brak turniejów -> pusta lista")
    void findAll_empty() {
        when(tournaments.findAllByOrderByIdDesc()).thenReturn(List.of());

        assertThat(service.findAll()).isEmpty();
    }

    @Test
    @DisplayName("findAllByParticipantUserId: zwraca turnieje, w których gra użytkownik")
    void findAllByParticipantUserId_ok() {
        AppUser player = user(7L, "gracz", Role.OBSERVER);
        Tournament t1 = tournament(3L, organizer, TournamentStatus.REGISTRATION);
        Tournament t2 = tournament(2L, organizer, TournamentStatus.FINISHED);
        when(participants.findByUserIdOrderByTournamentIdDesc(7L)).thenReturn(List.of(
                participantOfUser(100L, t1, player), participantOfUser(101L, t2, player)));

        List<TournamentResponse> result = service.findAllByParticipantUserId(7L);

        assertThat(result).extracting(TournamentResponse::id).containsExactly(3L, 2L);
    }

    @Test
    @DisplayName("findAllByParticipantUserId: użytkownik bez turniejów -> pusta lista")
    void findAllByParticipantUserId_empty() {
        when(participants.findByUserIdOrderByTournamentIdDesc(7L)).thenReturn(List.of());

        assertThat(service.findAllByParticipantUserId(7L)).isEmpty();
    }

    @Test
    @DisplayName("findAllByParticipantTeamId: zwraca turnieje, w których gra drużyna")
    void findAllByParticipantTeamId_ok() {
        Team team = team(20L, "Orły", organizer);
        Tournament t1 = tournament(4L, organizer, TournamentStatus.IN_PROGRESS);
        when(participants.findByTeamIdOrderByTournamentIdDesc(20L))
                .thenReturn(List.of(participantOfTeam(200L, t1, team)));

        List<TournamentResponse> result = service.findAllByParticipantTeamId(20L);

        assertThat(result).extracting(TournamentResponse::id).containsExactly(4L);
        assertThat(result.get(0).status()).isEqualTo("IN_PROGRESS");
    }

    @Test
    @DisplayName("findAllByParticipantTeamId: drużyna bez turniejów -> pusta lista")
    void findAllByParticipantTeamId_empty() {
        when(participants.findByTeamIdOrderByTournamentIdDesc(20L)).thenReturn(List.of());

        assertThat(service.findAllByParticipantTeamId(20L)).isEmpty();
    }
}
