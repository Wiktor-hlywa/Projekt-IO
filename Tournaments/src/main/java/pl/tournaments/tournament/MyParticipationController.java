package pl.tournaments.tournament;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.tournaments.security.AuthenticatedUser;

// Zapis i wypis zalogowanego gracza - id gracza bierzemy z sesji, nie z requestu
@RestController
@RequestMapping("/api/tournaments/{tournamentId}/participants/me")
public class MyParticipationController {

    private final ParticipantService service;

    public MyParticipationController(ParticipantService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void register(@PathVariable Long tournamentId,
                         @AuthenticationPrincipal AuthenticatedUser currentUser) {
        service.registerSelfPlayer(tournamentId, currentUser.id());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable Long tournamentId,
                         @AuthenticationPrincipal AuthenticatedUser currentUser) {
        service.withdraw(tournamentId, currentUser.id());
    }
}
