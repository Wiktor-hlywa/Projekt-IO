package pl.tournaments.registration;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import pl.tournaments.registration.dto.CreateRegistrationRequest;
import pl.tournaments.registration.dto.RegistrationRequestResponse;
import pl.tournaments.security.AuthenticatedUser;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RegistrationRequestController {

    private final RegistrationRequestService service;

    public RegistrationRequestController(RegistrationRequestService service) {
        this.service = service;
    }

    @PostMapping("/tournaments/{tournamentId}/registration-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationRequestResponse send(@PathVariable Long tournamentId,
                                            @RequestBody CreateRegistrationRequest request,
                                            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.send(tournamentId, currentUser.id(), request);
    }

    @GetMapping("/tournaments/{tournamentId}/registration-requests")
    public List<RegistrationRequestResponse> forTournament(@PathVariable Long tournamentId,
                                                           @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.forTournament(tournamentId, currentUser.id());
    }

    @GetMapping("/registration-requests/mine")
    public List<RegistrationRequestResponse> mine(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.mine(currentUser.id());
    }

    @PostMapping("/registration-requests/{requestId}/accept")
    public RegistrationRequestResponse accept(@PathVariable Long requestId,
                                              @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.decide(requestId, currentUser.id(), RegistrationRequestStatus.ACCEPTED);
    }

    @PostMapping("/registration-requests/{requestId}/reject")
    public RegistrationRequestResponse reject(@PathVariable Long requestId,
                                              @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.decide(requestId, currentUser.id(), RegistrationRequestStatus.REJECTED);
    }
}
