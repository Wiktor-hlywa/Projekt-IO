package pl.tournaments.tournament;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import pl.tournaments.security.AuthenticatedUser;
import pl.tournaments.tournament.dto.ParticipantResponse;

import java.util.List;

@RestController
@RequestMapping("api/tournaments/{tournamentId}/participants")
public class ParticipantController {
    private final ParticipantService service;

    public ParticipantController(ParticipantService service) {
        this.service = service;
    }

    @GetMapping
    public List<ParticipantResponse> list(@PathVariable Long tournamentId) {
        return service.findByTournamentId(tournamentId);
    }

    @PostMapping("/players")
    @ResponseStatus(HttpStatus.CREATED)
    public void registerPlayer(@PathVariable Long tournamentId, @RequestParam Long userId) {
        service.registerPlayer(tournamentId, userId);
    }

    @PostMapping("/teams")
    @ResponseStatus (HttpStatus.CREATED)
    public void registerTeam(@PathVariable Long tournamentId, @RequestParam Long teamId,
                             @AuthenticationPrincipal AuthenticatedUser currentUser) {
        service.registerTeam(tournamentId, teamId, currentUser.id(), currentUser.role());
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable Long tournamentId, @PathVariable Long userId) {
        service.withdraw(tournamentId, userId);
    }
}