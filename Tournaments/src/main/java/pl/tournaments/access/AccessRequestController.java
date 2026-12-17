package pl.tournaments.access;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import pl.tournaments.access.dto.AccessRequestResponse;
import pl.tournaments.security.AuthenticatedUser;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AccessRequestController {

    private final AccessRequestService service;

    public AccessRequestController(AccessRequestService service) {
        this.service = service;
    }

    // wyslanie prosby o wglad (PLAYER_ORGANIZER albo OBSERVER)
    @PostMapping("/tournaments/{tournamentId}/access-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public AccessRequestResponse send(@PathVariable Long tournamentId,
                                      @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.send(tournamentId, currentUser.id());
    }

    // prosby do mojego turnieju (tylko organizator)
    @GetMapping("/tournaments/{tournamentId}/access-requests")
    public List<AccessRequestResponse> forTournament(@PathVariable Long tournamentId,
                                                     @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.forTournament(tournamentId, currentUser.id());
    }

    // moje wyslane prosby
    @GetMapping("/access-requests/mine")
    public List<AccessRequestResponse> mine(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.mine(currentUser.id());
    }

    @PostMapping("/access-requests/{requestId}/accept")
    public AccessRequestResponse accept(@PathVariable Long requestId,
                                        @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.decide(requestId, currentUser.id(), AccessRequestStatus.ACCEPTED);
    }

    @PostMapping("/access-requests/{requestId}/reject")
    public AccessRequestResponse reject(@PathVariable Long requestId,
                                        @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.decide(requestId, currentUser.id(), AccessRequestStatus.REJECTED);
    }
}
