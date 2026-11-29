package pl.tournaments.tournament;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pl.tournaments.tournament.dto.MatchResponse;
import pl.tournaments.tournament.dto.ReportResultRequest;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MatchController {

    private final MatchService matchService;
    private final BracketService bracketService;
    private final TournamentRepository tournamentRepo;

    public MatchController(MatchService matchService,
                           BracketService bracketService,
                           TournamentRepository tournamentRepo) {
        this.matchService = matchService;
        this.bracketService = bracketService;
        this.tournamentRepo = tournamentRepo;
    }

    @GetMapping("/tournaments/{tournamentId}/bracket")
    public List<MatchResponse> getBracket(@PathVariable Long tournamentId) {
        return matchService.getBracket(tournamentId);
    }

    @PostMapping("/matches/{matchId}/result")
    public MatchResponse reportResult(@PathVariable Long matchId,
                                      @RequestBody ReportResultRequest request) {
        return matchService.reportResult(matchId, request.winnerId());
    }

    @PostMapping("/tournaments/{tournamentId}/generate-bracket")
    @ResponseStatus(HttpStatus.CREATED)
    public List<MatchResponse> generateBracket(@PathVariable Long tournamentId) {
        Tournament tournament = tournamentRepo.findById(tournamentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found"));
        bracketService.generate(tournament);
        return matchService.getBracket(tournamentId);
    }
}