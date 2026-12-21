package pl.tournaments.tournament;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.Role;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static pl.tournaments.TestData.assertStatus;
import static pl.tournaments.TestData.participantOfUser;
import static pl.tournaments.TestData.tournament;
import static pl.tournaments.TestData.user;

/**
 * Uczestnicy są losowani (Collections.shuffle), więc testy sprawdzają strukturę drabinki
 * (liczbę meczów, rund, wolne losy), a nie konkretne pary.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BracketService")
class BracketServiceTest {

    private static final Long TOURNAMENT_ID = 5L;

    @Mock
    private MatchRepository matchRepository;
    @Mock
    private ParticipantRepo participantRepo;
    @Mock
    private TournamentRepository tournamentRepo;
    @InjectMocks
    private BracketService service;

    private Tournament tournament;

    @BeforeEach
    void setUp() {
        AppUser organizer = user(1L, "organizator", Role.PLAYER_ORGANIZER);
        tournament = tournament(TOURNAMENT_ID, organizer, TournamentStatus.REGISTRATION);
    }

    private List<Participant> participants(int count) {
        List<Participant> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            AppUser player = user(100L + i, "gracz" + i, Role.OBSERVER);
            list.add(participantOfUser((long) i, tournament, player));
        }
        return list;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<Match> generateAndCaptureMatches(int count) {
        List<Participant> list = participants(count);
        when(matchRepository.existsByTournamentId(TOURNAMENT_ID)).thenReturn(false);
        when(participantRepo.findByTournamentId(TOURNAMENT_ID)).thenReturn(list);

        service.generate(tournament);

        ArgumentCaptor<Iterable> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(matchRepository).saveAll(captor.capture());
        List<Match> saved = new ArrayList<>();
        captor.getValue().forEach(m -> saved.add((Match) m));
        return saved;
    }

    private static List<Match> round(List<Match> matches, int round) {
        return matches.stream().filter(m -> m.getRound() == round).toList();
    }

    // ---------- błędne dane ----------

    @Test
    @DisplayName("generate: drabinka już istnieje -> 409, nic nie zapisuje")
    void generate_alreadyGenerated_conflict() {
        when(matchRepository.existsByTournamentId(TOURNAMENT_ID)).thenReturn(true);

        assertStatus(() -> service.generate(tournament), HttpStatus.CONFLICT);

        verify(matchRepository, never()).saveAll(any());
        verify(tournamentRepo, never()).save(any());
        assertThat(tournament.getStatus()).isEqualTo(TournamentStatus.REGISTRATION);
    }

    @ParameterizedTest(name = "{0} uczestników -> 400")
    @ValueSource(ints = {0, 1})
    @DisplayName("generate: mniej niż 2 uczestników jest odrzucane")
    void generate_tooFewParticipants_badRequest(int count) {
        when(matchRepository.existsByTournamentId(TOURNAMENT_ID)).thenReturn(false);
        when(participantRepo.findByTournamentId(TOURNAMENT_ID)).thenReturn(participants(count));

        assertStatus(() -> service.generate(tournament), HttpStatus.BAD_REQUEST);

        verify(matchRepository, never()).saveAll(any());
        verify(tournamentRepo, never()).save(any());
        assertThat(tournament.getStatus()).isEqualTo(TournamentStatus.REGISTRATION);
    }

    // ---------- poprawne przypadki ----------

    @Test
    @DisplayName("generate: 2 uczestników -> jeden mecz (finał), obaj przypisani")
    void generate_two() {
        List<Match> matches = generateAndCaptureMatches(2);

        assertThat(matches).hasSize(1);
        Match finalMatch = matches.get(0);
        assertThat(finalMatch.getRound()).isEqualTo(1);
        assertThat(finalMatch.getPosition()).isEqualTo(0);
        assertThat(finalMatch.getParticipant1()).isNotNull();
        assertThat(finalMatch.getParticipant2()).isNotNull();
        assertThat(finalMatch.getParticipant1()).isNotSameAs(finalMatch.getParticipant2());
        assertThat(finalMatch.getWinner()).isNull();
    }

    @Test
    @DisplayName("generate: 4 uczestników -> 2 mecze w rundzie 1 i finał, bez wolnych losów")
    void generate_four() {
        List<Match> matches = generateAndCaptureMatches(4);

        assertThat(matches).hasSize(3);
        assertThat(round(matches, 1)).hasSize(2)
                .allSatisfy(m -> {
                    assertThat(m.getParticipant1()).isNotNull();
                    assertThat(m.getParticipant2()).isNotNull();
                    assertThat(m.getWinner()).isNull();
                });
        Match finalMatch = round(matches, 2).get(0);
        assertThat(finalMatch.getParticipant1()).isNull();
        assertThat(finalMatch.getParticipant2()).isNull();
    }

    @Test
    @DisplayName("generate: 3 uczestników -> rozmiar drabinki 4, jeden wolny los trafia do finału")
    void generate_three_oneBye() {
        List<Match> matches = generateAndCaptureMatches(3);

        assertThat(matches).hasSize(3);
        List<Match> firstRound = round(matches, 1);
        Match full = firstRound.stream().filter(m -> m.getParticipant2() != null).findFirst().orElseThrow();
        Match bye = firstRound.stream().filter(m -> m.getParticipant2() == null).findFirst().orElseThrow();

        assertThat(full.getPosition()).isEqualTo(0);
        assertThat(full.getWinner()).isNull();
        assertThat(bye.getPosition()).isEqualTo(1);
        assertThat(bye.getParticipant1()).isNotNull();
        assertThat(bye.getWinner()).isSameAs(bye.getParticipant1());

        Match finalMatch = round(matches, 2).get(0);
        assertThat(finalMatch.getParticipant1()).isNull();
        assertThat(finalMatch.getParticipant2()).isSameAs(bye.getWinner());
    }

    @Test
    @DisplayName("generate: 5 uczestników -> 7 meczów, 3 wolne losy awansują na właściwe miejsca")
    void generate_five_threeByes() {
        List<Match> matches = generateAndCaptureMatches(5);

        assertThat(matches).hasSize(7);
        assertThat(round(matches, 1)).hasSize(4);
        assertThat(round(matches, 2)).hasSize(2);
        assertThat(round(matches, 3)).hasSize(1);

        List<Match> firstRound = round(matches, 1);
        List<Match> byes = firstRound.stream().filter(m -> m.getParticipant2() == null).toList();
        assertThat(byes).hasSize(3);
        assertThat(byes).allSatisfy(m -> assertThat(m.getWinner()).isSameAs(m.getParticipant1()));

        // mecz 0 w rundzie 1 jest jedynym pełnym, bez zwycięzcy
        Match full = firstRound.get(0);
        assertThat(full.getParticipant2()).isNotNull();
        assertThat(full.getWinner()).isNull();

        List<Match> secondRound = round(matches, 2);
        Match r2p0 = secondRound.get(0);
        Match r2p1 = secondRound.get(1);
        // mecz 1 -> runda 2, poz. 0, slot 2; mecz 2 -> poz. 1, slot 1; mecz 3 -> poz. 1, slot 2
        assertThat(r2p0.getParticipant1()).isNull();
        assertThat(r2p0.getParticipant2()).isSameAs(firstRound.get(1).getWinner());
        assertThat(r2p1.getParticipant1()).isSameAs(firstRound.get(2).getWinner());
        assertThat(r2p1.getParticipant2()).isSameAs(firstRound.get(3).getWinner());
    }

    @Test
    @DisplayName("generate: 8 uczestników -> 7 meczów, runda 1 w pełni obsadzona")
    void generate_eight_noByes() {
        List<Match> matches = generateAndCaptureMatches(8);

        assertThat(matches).hasSize(7);
        assertThat(round(matches, 1)).hasSize(4)
                .allSatisfy(m -> {
                    assertThat(m.getParticipant1()).isNotNull();
                    assertThat(m.getParticipant2()).isNotNull();
                    assertThat(m.getWinner()).isNull();
                });
        assertThat(round(matches, 2)).allSatisfy(m -> {
            assertThat(m.getParticipant1()).isNull();
            assertThat(m.getParticipant2()).isNull();
        });
    }

    @ParameterizedTest(name = "{0} uczestników")
    @ValueSource(ints = {2, 3, 4, 5, 6, 7, 8, 9, 12, 15, 16, 17, 32})
    @DisplayName("generate: struktura drabinki - liczba meczów, pozycje i brak duplikatów uczestników")
    void generate_structure(int count) {
        List<Match> matches = generateAndCaptureMatches(count);

        int bracketSize = Integer.highestOneBit(count - 1) << 1;
        int rounds = Integer.numberOfTrailingZeros(bracketSize);

        assertThat(matches).hasSize(bracketSize - 1);

        for (int r = 1; r <= rounds; r++) {
            List<Match> inRound = round(matches, r);
            assertThat(inRound).hasSize(bracketSize >> r);
            List<Integer> positions = inRound.stream().map(Match::getPosition).sorted().toList();
            assertThat(positions).containsExactlyElementsOf(
                    java.util.stream.IntStream.range(0, inRound.size()).boxed().toList());
        }

        // każdy uczestnik występuje w rundzie 1 dokładnie raz
        List<Participant> placed = new ArrayList<>();
        for (Match m : round(matches, 1)) {
            if (m.getParticipant1() != null) placed.add(m.getParticipant1());
            if (m.getParticipant2() != null) placed.add(m.getParticipant2());
        }
        assertThat(placed).hasSize(count);
        Set<Participant> unique = new HashSet<>(placed);
        assertThat(unique).hasSize(count);

        // wolne losy: tyle, ile brakuje do pełnej drabinki
        long byes = round(matches, 1).stream().filter(m -> m.getWinner() != null).count();
        assertThat(byes).isEqualTo(bracketSize - count);

        // wszystkie mecze należą do tego turnieju
        assertThat(matches.stream().map(Match::getTournament).collect(Collectors.toSet()))
                .containsExactly(tournament);
    }

    @Test
    @DisplayName("generate: po wygenerowaniu turniej ma status IN_PROGRESS i jest zapisany")
    void generate_setsInProgressAndSaves() {
        generateAndCaptureMatches(4);

        assertThat(tournament.getStatus()).isEqualTo(TournamentStatus.IN_PROGRESS);
        verify(tournamentRepo).save(tournament);
    }
}
