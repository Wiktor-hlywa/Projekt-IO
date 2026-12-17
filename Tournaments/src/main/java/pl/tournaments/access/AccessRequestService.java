package pl.tournaments.access;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.tournaments.access.dto.AccessRequestResponse;
import pl.tournaments.security.TournamentAccess;
import pl.tournaments.tournament.Tournament;
import pl.tournaments.tournament.TournamentRepository;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.AppUserRepository;

import java.util.List;

@Service
public class AccessRequestService {

    private final AccessRequestRepository requests;
    private final TournamentRepository tournaments;
    private final AppUserRepository users;
    private final TournamentAccess access;

    public AccessRequestService(AccessRequestRepository requests, TournamentRepository tournaments,
                                AppUserRepository users, TournamentAccess access) {
        this.requests = requests;
        this.tournaments = tournaments;
        this.users = users;
        this.access = access;
    }

    @Transactional
    public AccessRequestResponse send(Long tournamentId, Long userId) {
        Tournament tournament = tournaments.findById(tournamentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Brak turnieju o id " + tournamentId));

        if (access.isOrganizerOrPlayer(tournamentId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Masz juz pelny wglad w ten turniej");
        }

        AccessRequest existing = requests.findByTournamentIdAndUserId(tournamentId, userId).orElse(null);
        if (existing != null) {
            // po odrzuceniu mozna poprosic jeszcze raz
            if (existing.getStatus() != AccessRequestStatus.REJECTED) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Prosba do tego turnieju juz istnieje");
            }
            existing.setStatus(AccessRequestStatus.PENDING);
            return AccessRequestResponse.from(existing);
        }

        AppUser user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Brak uzytkownika o id " + userId));

        return AccessRequestResponse.from(requests.save(new AccessRequest(tournament, user)));
    }

    @Transactional(readOnly = true)
    public List<AccessRequestResponse> forTournament(Long tournamentId, Long currentUserId) {
        requireOrganizer(tournamentId, currentUserId);
        return requests.findByTournamentIdOrderByIdAsc(tournamentId).stream()
                .map(AccessRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AccessRequestResponse> mine(Long userId) {
        return requests.findByUserIdOrderByIdDesc(userId).stream()
                .map(AccessRequestResponse::from)
                .toList();
    }

    @Transactional
    public AccessRequestResponse decide(Long requestId, Long currentUserId, AccessRequestStatus newStatus) {
        AccessRequest request = requests.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Brak prosby o id " + requestId));

        requireOrganizer(request.getTournament().getId(), currentUserId);

        request.setStatus(newStatus);
        return AccessRequestResponse.from(request);
    }

    // prosby obsluguje tylko organizator danego turnieju (admin nie)
    private void requireOrganizer(Long tournamentId, Long userId) {
        if (!access.isOrganizer(tournamentId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Tylko organizator turnieju moze obslugiwac prosby");
        }
    }
}
