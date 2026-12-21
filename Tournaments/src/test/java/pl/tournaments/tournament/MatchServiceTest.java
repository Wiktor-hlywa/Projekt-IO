package pl.tournaments.tournament;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import pl.tournaments.team.Team;
import pl.tournaments.tournament.dto.MatchResponse;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.Role;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pl.tournaments.TestData.assertStatus;
import static pl.tournaments.TestData.match;
import static pl.tournaments.TestData.participantOfTeam;
import static pl.tournaments.TestData.participantOfUser;
import static pl.tournaments.TestData.team;
import static pl.tournaments.TestData.tournament;
import static pl.tournaments.TestData.user;

@ExtendWith(MockitoExtension.class)
@DisplayName("MatchService")
class MatchServiceTest {

    private static final Long TOURNAMENT_ID = 5L;
    private static final Long MATCH_ID = 50L;
    private static final Long P1_ID = 101L;
    private static final Long P2_ID = 102L;

    @Mock
    private MatchRepository matchRepository;
    @Mock
    private TournamentRepository tournamentRepo;
    @InjectMocks
    private MatchService service;

    private Tournament tournament;
    private Participant p1;
    private Participant p2;

    @BeforeEach
    void setUp() {
        AppUser organizer = user(1L, "organizator", Role.PLAYER_ORGANIZER);
        tournament = tournament(TOURNAMENT_ID, organizer, TournamentStatus.IN_PROGRESS);
        p1 = participantOfUser(P1_ID, tournament, user(11L, "alfa", Role.OBSERVER));
        p2 = participantOfUser(P2_ID, tournament, user(12L, "beta", Role.OBSERVER));
    }

    /** Mecz rundy 1 na zadanej pozycji, z obydwoma uczestnikami. */
    private Match fullMatch(int round, int position) {
        Match m = match(MATCH_ID, tournament, round, position);
        m.setParticipant1(p1);
        m.setParticipant2(p2);
        return m;
    }

    // ---------- getBracket ----------

    @Test
    @DisplayName("getBracket: brak turnieju -> 404")
    void getBracket_tournamentNotFound() {
        when(tournamentRepo.existsById(TOURNAMENT_ID)).thenReturn(false);

        assertStatus(() -> service.getBracket(TOURNAMENT_ID), HttpStatus.NOT_FOUND);

        verify(matchRepository, never()).findByTournamentIdOrderByRoundAscPositionAsc(any());
    }

    @Test
    @DisplayName("getBracket: turniej bez drabinki -> pusta lista")
    void getBracket_empty() {
        when(tournamentRepo.existsById(TOURNAMENT_ID)).thenReturn(true);
        when(matchRepository.findByTournamentIdOrderByRoundAscPositionAsc(TOURNAMENT_ID)).thenReturn(List.of());

        assertThat(service.getBracket(TOURNAMENT_ID)).isEmpty();
    }

    @Test
    @DisplayName("getBracket: mapuje mecze, nazwy graczy i drużyn oraz puste miejsca")
    void getBracket_mapsNamesAndEmptySlots() {
        Team team = team(30L, "Orły", p1.getUser());
        Participant teamParticipant = participantOfTeam(103L, tournament, team);

        Match played = fullMatch(1, 0);
        played.setWinner(p1);
        Match withTeam = match(51L, tournament, 1, 1);
        withTeam.setParticipant1(teamParticipant);
        Match emptyFinal = match(52L, tournament, 2, 0);

        when(tournamentRepo.existsById(TOURNAMENT_ID)).thenReturn(true);
        when(matchRepository.findByTournamentIdOrderByRoundAscPositionAsc(TOURNAMENT_ID))
                .thenReturn(List.of(played, withTeam, emptyFinal));

        List<MatchResponse> result = service.getBracket(TOURNAMENT_ID);

        assertThat(result).hasSize(3);

        MatchResponse first = result.get(0);
        assertThat(first.id()).isEqualTo(MATCH_ID);
        assertThat(first.round()).isEqualTo(1);
        assertThat(first.position()).isEqualTo(0);
        assertThat(first.participant1Id()).isEqualTo(P1_ID);
        assertThat(first.participant1Name()).isEqualTo("alfa");
        assertThat(first.participant2Id()).isEqualTo(P2_ID);
        assertThat(first.participant2Name()).isEqualTo("beta");
        assertThat(first.winnerId()).isEqualTo(P1_ID);
        assertThat(first.winnerName()).isEqualTo("alfa");

        MatchResponse second = result.get(1);
        assertThat(second.participant1Name()).isEqualTo("Orły");
        assertThat(second.participant2Id()).isNull();
        assertThat(second.participant2Name()).isNull();
        assertThat(second.winnerId()).isNull();

        MatchResponse third = result.get(2);
        assertThat(third.participant1Id()).isNull();
        assertThat(third.participant2Id()).isNull();
        assertThat(third.winnerName()).isNull();
    }

    // ---------- reportResult: błędne dane i niedozwolone stany ----------

    @Test
    @DisplayName("reportResult: brak meczu -> 404")
    void reportResult_matchNotFound() {
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.reportResult(MATCH_ID, P1_ID), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("reportResult: brak pierwszego uczestnika -> 400")
    void reportResult_participant1Missing() {
        Match m = match(MATCH_ID, tournament, 1, 0);
        m.setParticipant2(p2);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));

        assertStatus(() -> service.reportResult(MATCH_ID, P2_ID), HttpStatus.BAD_REQUEST);

        assertThat(m.getWinner()).isNull();
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("reportResult: brak drugiego uczestnika (wolny los) -> 400")
    void reportResult_participant2Missing() {
        Match m = match(MATCH_ID, tournament, 1, 0);
        m.setParticipant1(p1);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));

        assertStatus(() -> service.reportResult(MATCH_ID, P1_ID), HttpStatus.BAD_REQUEST);

        assertThat(m.getWinner()).isNull();
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("reportResult: wynik już zgłoszony -> 409, zwycięzca bez zmian")
    void reportResult_alreadyReported_conflict() {
        Match m = fullMatch(1, 0);
        m.setWinner(p1);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));

        assertStatus(() -> service.reportResult(MATCH_ID, P2_ID), HttpStatus.CONFLICT);

        assertThat(m.getWinner()).isSameAs(p1);
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("reportResult: brak id zwycięzcy -> 400")
    void reportResult_nullWinnerId() {
        Match m = fullMatch(1, 0);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));

        assertStatus(() -> service.reportResult(MATCH_ID, null), HttpStatus.BAD_REQUEST);

        assertThat(m.getWinner()).isNull();
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("reportResult: zwycięzca spoza meczu -> 400")
    void reportResult_winnerNotInMatch() {
        Match m = fullMatch(1, 0);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));

        assertStatus(() -> service.reportResult(MATCH_ID, 999L), HttpStatus.BAD_REQUEST);

        assertThat(m.getWinner()).isNull();
        verify(matchRepository, never()).save(any());
        verify(tournamentRepo, never()).save(any());
    }

    // ---------- reportResult: poprawne zgłoszenia ----------

    @Test
    @DisplayName("reportResult: wygrywa uczestnik 1 z parzystej pozycji -> awans na miejsce 1 w następnym meczu")
    void reportResult_p1Wins_evenPosition_advancesToSlot1() {
        Match m = fullMatch(1, 0);
        Match next = match(60L, tournament, 2, 0);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));
        when(matchRepository.findByTournamentIdAndRoundAndPosition(TOURNAMENT_ID, 2, 0))
                .thenReturn(Optional.of(next));
        when(matchRepository.save(any(Match.class))).thenAnswer(inv -> inv.getArgument(0));

        MatchResponse response = service.reportResult(MATCH_ID, P1_ID);

        assertThat(m.getWinner()).isSameAs(p1);
        assertThat(next.getParticipant1()).isSameAs(p1);
        assertThat(next.getParticipant2()).isNull();
        assertThat(response.winnerId()).isEqualTo(P1_ID);
        assertThat(response.winnerName()).isEqualTo("alfa");
        verify(matchRepository).save(next);
        verify(matchRepository).save(m);
        verify(tournamentRepo, never()).save(any());
        assertThat(tournament.getStatus()).isEqualTo(TournamentStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("reportResult: wygrywa uczestnik 2 z nieparzystej pozycji -> awans na miejsce 2 w następnym meczu")
    void reportResult_p2Wins_oddPosition_advancesToSlot2() {
        Match m = fullMatch(1, 3);
        Match next = match(60L, tournament, 2, 1);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));
        when(matchRepository.findByTournamentIdAndRoundAndPosition(TOURNAMENT_ID, 2, 1))
                .thenReturn(Optional.of(next));
        when(matchRepository.save(any(Match.class))).thenAnswer(inv -> inv.getArgument(0));

        MatchResponse response = service.reportResult(MATCH_ID, P2_ID);

        assertThat(m.getWinner()).isSameAs(p2);
        assertThat(next.getParticipant1()).isNull();
        assertThat(next.getParticipant2()).isSameAs(p2);
        assertThat(response.winnerName()).isEqualTo("beta");
        verify(matchRepository).save(next);
    }

    @Test
    @DisplayName("reportResult: nieparzysta pozycja, wygrywa uczestnik 1 -> miejsce 2 w następnym meczu")
    void reportResult_oddPosition_p1Wins_advancesToSlot2() {
        Match m = fullMatch(1, 1);
        Match next = match(60L, tournament, 2, 0);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));
        when(matchRepository.findByTournamentIdAndRoundAndPosition(TOURNAMENT_ID, 2, 0))
                .thenReturn(Optional.of(next));
        when(matchRepository.save(any(Match.class))).thenAnswer(inv -> inv.getArgument(0));

        service.reportResult(MATCH_ID, P1_ID);

        assertThat(next.getParticipant1()).isNull();
        assertThat(next.getParticipant2()).isSameAs(p1);
    }

    @Test
    @DisplayName("reportResult: wynik finału kończy turniej (status FINISHED)")
    void reportResult_finalMatch_finishesTournament() {
        Match finalMatch = fullMatch(3, 0);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(finalMatch));
        when(matchRepository.findByTournamentIdAndRoundAndPosition(TOURNAMENT_ID, 4, 0))
                .thenReturn(Optional.empty());
        when(matchRepository.save(any(Match.class))).thenAnswer(inv -> inv.getArgument(0));

        MatchResponse response = service.reportResult(MATCH_ID, P2_ID);

        assertThat(finalMatch.getWinner()).isSameAs(p2);
        assertThat(tournament.getStatus()).isEqualTo(TournamentStatus.FINISHED);
        assertThat(response.winnerId()).isEqualTo(P2_ID);
        verify(tournamentRepo).save(tournament);
    }

    @Test
    @DisplayName("reportResult: zwycięzca-drużyna jest zwracany pod nazwą drużyny")
    void reportResult_teamParticipantName() {
        Team team = team(30L, "Orły", p1.getUser());
        Participant teamParticipant = participantOfTeam(103L, tournament, team);
        Match m = match(MATCH_ID, tournament, 1, 0);
        m.setParticipant1(teamParticipant);
        m.setParticipant2(p2);
        when(matchRepository.findById(MATCH_ID)).thenReturn(Optional.of(m));
        when(matchRepository.findByTournamentIdAndRoundAndPosition(TOURNAMENT_ID, 2, 0))
                .thenReturn(Optional.empty());
        when(matchRepository.save(any(Match.class))).thenAnswer(inv -> inv.getArgument(0));

        MatchResponse response = service.reportResult(MATCH_ID, 103L);

        assertThat(response.winnerId()).isEqualTo(103L);
        assertThat(response.winnerName()).isEqualTo("Orły");
    }
}
