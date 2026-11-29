package pl.tournaments.tournament;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.tournaments.tournament.dto.MatchResponse;

import java.util.List;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final TournamentRepository tournamentRepo;

    public MatchService(MatchRepository matchRepository, TournamentRepository tournamentRepo) {
        this.matchRepository = matchRepository;
        this.tournamentRepo = tournamentRepo;
    }

    @Transactional(readOnly = true)
    public List<MatchResponse> getBracket(Long tournamentId) {
        if (!tournamentRepo.existsById(tournamentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono turnieju");
        }
        return matchRepository.findByTournamentIdOrderByRoundAscPositionAsc(tournamentId)
                .stream()
                .map(MatchService::toResponse)
                .toList();
    }

    @Transactional
    public MatchResponse reportResult(Long matchId, Long winnerParticipantId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono meczu"));

        Participant p1 = match.getParticipant1();
        Participant p2 = match.getParticipant2();

        if (p1 == null || p2 == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Obaj uczestnicy muszą być przypisani przed zgłoszeniem wyniku");
        }
        if (match.getWinner() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Wynik już był zgłoszony");
        }
        if (winnerParticipantId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Potrzebne jest ID wygranego");
        }

        Participant winner;
        if (winnerParticipantId.equals(p1.getId())) {
            winner = p1;
        } else if (winnerParticipantId.equals(p2.getId())) {
            winner = p2;
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Zwycięzcą musi być jeden z uczestników meczu");
        }

        match.setWinner(winner);

        Long tournamentId = match.getTournament().getId();
        int position = match.getPosition();

        var nextMatch = matchRepository.findByTournamentIdAndRoundAndPosition(
                tournamentId, match.getRound() + 1, position / 2);

        if (nextMatch.isPresent()) {
            Match next = nextMatch.get();
            if (position % 2 == 0) {
                next.setParticipant1(winner);
            } else {
                next.setParticipant2(winner);
            }
            matchRepository.save(next);
        } else {
            Tournament tournament = match.getTournament();
            tournament.setStatus(TournamentStatus.FINISHED);
            tournamentRepo.save(tournament);
        }

        return toResponse(matchRepository.save(match));
    }

    private static MatchResponse toResponse(Match match) {
        Participant p1 = match.getParticipant1();
        Participant p2 = match.getParticipant2();
        Participant w = match.getWinner();
        return new MatchResponse(
                match.getId(),
                match.getRound(),
                match.getPosition(),
                p1 != null ? p1.getId() : null,
                participantName(p1),
                p2 != null ? p2.getId() : null,
                participantName(p2),
                w != null ? w.getId() : null,
                participantName(w)
        );
    }

    // gracz indywidualny -> nickname, drużyna -> nazwa drużyny
    private static String participantName(Participant participant) {
        if (participant == null) {
            return null;
        }
        if (participant.getUser() != null) {
            return participant.getUser().getNickname();
        }
        if (participant.getTeam() != null) {
            return participant.getTeam().getName();
        }
        return null;
    }
}