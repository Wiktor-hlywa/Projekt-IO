package pl.tournaments.tournament;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class BracketService {

    private final MatchRepository matchRepository;
    private final ParticipantRepo participantRepo;
    private final TournamentRepository tournamentRepo;

    public BracketService(MatchRepository matchRepository,
                          ParticipantRepo participantRepo,
                          TournamentRepository tournamentRepo) {
        this.matchRepository = matchRepository;
        this.participantRepo = participantRepo;
        this.tournamentRepo = tournamentRepo;
    }

    @Transactional
    public void generate(Tournament tournament) {
        Long tournamentId = tournament.getId();

        if (matchRepository.existsByTournamentId(tournamentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Drabinka do tego turnieju została już wygenerowana");
        }

        List<Participant> participants = new ArrayList<>(participantRepo.findByTournamentId(tournamentId));
        int count = participants.size();
        if (count < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Wymaganych jest przynajmniej 2 uczestników do wygenerowania drabinki");
        }

        Collections.shuffle(participants);

        int bracketSize = Integer.highestOneBit(count - 1) << 1;
        int totalRounds = Integer.numberOfTrailingZeros(bracketSize);

        List<List<Match>> rounds = new ArrayList<>();
        for (int round = 1; round <= totalRounds; round++) {
            int matchesInRound = bracketSize >> round;
            List<Match> matches = new ArrayList<>();
            for (int position = 0; position < matchesInRound; position++) {
                matches.add(new Match(tournament, round, position));
            }
            rounds.add(matches);
        }

        List<Match> firstRound = rounds.get(0);
        int firstRoundMatches = firstRound.size();
        for (int i = 0; i < count; i++) {
            if (i < firstRoundMatches) {
                firstRound.get(i).setParticipant1(participants.get(i));
            } else {
                firstRound.get(i - firstRoundMatches).setParticipant2(participants.get(i));
            }
        }

        if (totalRounds > 1) {
            List<Match> secondRound = rounds.get(1);
            for (Match match : firstRound) {
                if (match.getParticipant1() != null && match.getParticipant2() == null) {
                    match.setWinner(match.getParticipant1());
                    int pos = match.getPosition();
                    Match next = secondRound.get(pos / 2);
                    if (pos % 2 == 0) {
                        next.setParticipant1(match.getParticipant1());
                    } else {
                        next.setParticipant2(match.getParticipant1());
                    }
                }
            }
        }

        List<Match> allMatches = new ArrayList<>();
        for (List<Match> roundMatches : rounds) {
            allMatches.addAll(roundMatches);
        }
        matchRepository.saveAll(allMatches);

        tournament.setStatus(TournamentStatus.IN_PROGRESS);
        tournamentRepo.save(tournament);
    }
}