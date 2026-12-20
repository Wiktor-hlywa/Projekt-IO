package pl.tournaments.tournament;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import pl.tournaments.security.AuthenticatedUser;
import pl.tournaments.tournament.dto.CreateTournamentRequest;
import pl.tournaments.tournament.dto.TournamentResponse;

import java.util.List;

@RestController
@RequestMapping("/api/tournaments")
public class TournamentController {

    private final TournamentService service;

    public TournamentController(TournamentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TournamentResponse create(@Valid @RequestBody CreateTournamentRequest req,
                                     @AuthenticationPrincipal AuthenticatedUser currentUser) {
        if (req.maxParticipants() < 2) {
            throw new IllegalArgumentException("Maksymalna liczba uczestników musi być większa lub równa 2");
        }

        return service.create(req, currentUser.id());
    }

    @PostMapping("/{tournamentId}/open-registration")
    public void openRegistration(@PathVariable Long tournamentId) {
        service.openRegistration(tournamentId);
    }

    @PostMapping("/{tournamentId}/start")
    public void start(@PathVariable Long tournamentId) {
        service.start(tournamentId);
    }

    @DeleteMapping("/{tournamentId}")
    public void delete(@PathVariable Long tournamentId) {
        service.delete(tournamentId);
    }

    @GetMapping
    public List<TournamentResponse> list() {
        return service.findAll();
    }

    @GetMapping("/playing")
    public List<TournamentResponse> listPlaying(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return service.findAllByParticipantUserId(currentUser.id());
    }

    @GetMapping("/participants/users/{userId}")
    public List<TournamentResponse> listByUserParticipant(@PathVariable Long userId) {
        return service.findAllByParticipantUserId(userId);
    }

    @GetMapping("/participants/teams/{teamId}")
    public List<TournamentResponse> listByTeamParticipant(@PathVariable Long teamId) {
        return service.findAllByParticipantTeamId(teamId);
    }
}