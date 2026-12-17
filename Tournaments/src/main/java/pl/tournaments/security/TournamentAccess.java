package pl.tournaments.security;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import pl.tournaments.access.AccessRequestRepository;
import pl.tournaments.access.AccessRequestStatus;
import pl.tournaments.team.TeamRepo;
import pl.tournaments.tournament.ParticipantRepo;
import pl.tournaments.tournament.TournamentRepository;
import pl.tournaments.user.Role;

// Kto moze zarzadzac turniejem i kto widzi jego szczegoly - uzywane w SecurityConfig
@Component
public class TournamentAccess {

    private final TournamentRepository tournaments;
    private final ParticipantRepo participants;
    private final TeamRepo teams;
    private final AccessRequestRepository accessRequests;

    public TournamentAccess(TournamentRepository tournaments, ParticipantRepo participants,
                            TeamRepo teams, AccessRequestRepository accessRequests) {
        this.tournaments = tournaments;
        this.participants = participants;
        this.teams = teams;
        this.accessRequests = accessRequests;
    }

    // organizator turnieju albo admin
    public boolean canManage(Authentication authentication, Long tournamentId) {
        AuthenticatedUser user = currentUser(authentication);
        if (user == null || tournamentId == null) {
            return false;
        }
        if (user.role() == Role.ADMIN) {
            return true;
        }
        return isOrganizer(tournamentId, user.id());
    }

    // organizator turnieju, do ktorego nalezy mecz, albo admin
    public boolean canManageMatch(Authentication authentication, Long matchId) {
        if (currentUser(authentication) == null || matchId == null) {
            return false;
        }
        Long tournamentId = tournaments.findTournamentIdByMatchId(matchId).orElse(null);
        if (tournamentId == null) {
            return true; // brak meczu - niech kontroler zwroci 404
        }
        return canManage(authentication, tournamentId);
    }

    // admin, organizator, grajacy (sam albo w druzynie) albo z zaakceptowana prosba
    public boolean canSeeDetails(Authentication authentication, Long tournamentId) {
        AuthenticatedUser user = currentUser(authentication);
        if (user == null || tournamentId == null) {
            return false;
        }
        if (user.role() == Role.ADMIN) {
            return true;
        }
        if (isOrganizerOrPlayer(tournamentId, user.id())) {
            return true;
        }
        return accessRequests.existsByTournamentIdAndUserIdAndStatus(
                tournamentId, user.id(), AccessRequestStatus.ACCEPTED);
    }

    public boolean isOrganizer(Long tournamentId, Long userId) {
        return tournaments.existsByIdAndOrganizerId(tournamentId, userId);
    }

    public boolean isOrganizerOrPlayer(Long tournamentId, Long userId) {
        return isOrganizer(tournamentId, userId)
                || participants.existsByTournamentIdAndUserId(tournamentId, userId)
                || teams.isMemberOfRegisteredTeam(tournamentId, userId);
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        return null;
    }
}
