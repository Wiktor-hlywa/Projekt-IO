package pl.tournaments.registration;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.tournaments.registration.dto.CreateRegistrationRequest;
import pl.tournaments.registration.dto.RegistrationRequestResponse;
import pl.tournaments.security.TournamentAccess;
import pl.tournaments.team.Team;
import pl.tournaments.team.TeamRepo;
import pl.tournaments.tournament.Participant;
import pl.tournaments.tournament.ParticipantRepo;
import pl.tournaments.tournament.Tournament;
import pl.tournaments.tournament.TournamentOpenness;
import pl.tournaments.tournament.TournamentRepository;
import pl.tournaments.tournament.TournamentStatus;
import pl.tournaments.tournament.TournamentType;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.AppUserRepository;
import pl.tournaments.user.Role;

import java.util.List;

@Service
public class RegistrationRequestService {

    private final RegistrationRequestRepository requests;
    private final TournamentRepository tournaments;
    private final ParticipantRepo participants;
    private final AppUserRepository users;
    private final TeamRepo teams;
    private final TournamentAccess access;

    public RegistrationRequestService(RegistrationRequestRepository requests, TournamentRepository tournaments,
                                      ParticipantRepo participants, AppUserRepository users, TeamRepo teams,
                                      TournamentAccess access) {
        this.requests = requests;
        this.tournaments = tournaments;
        this.participants = participants;
        this.users = users;
        this.teams = teams;
        this.access = access;
    }

    @Transactional
    public RegistrationRequestResponse send(Long tournamentId, Long requesterId, CreateRegistrationRequest req) {
        Tournament tournament = findTournament(tournamentId);
        requireRegistrationOpen(tournament);
        if (tournament.getOpenness() != TournamentOpenness.CLOSED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Turniej jest otwarty — zapisz się bezpośrednio");
        }

        AppUser requester = findUser(requesterId);
        RegistrationRequest existing;
        AppUser requestedUser = null;
        Team requestedTeam = null;

        if (tournament.getType() == TournamentType.INDIVIDUAL) {
            if (req.teamId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Turniej indywidualny przyjmuje zgłoszenia pojedynczych graczy");
            }
            requirePlayer(requester);
            requireNotOrganizer(tournament, requesterId);
            if (participants.existsByTournamentIdAndUserId(tournamentId, requesterId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Jestes juz zapisany do turnieju");
            }
            requestedUser = requester;
            existing = requests.findByTournamentIdAndUserIdAndTeamIsNull(tournamentId, requesterId).orElse(null);
        } else {
            if (req.teamId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Do turnieju druzynowego nalezy zglosic druzyne");
            }
            requirePlayer(requester);
            requestedTeam = findTeam(req.teamId());
            if (requestedTeam.getCaptain() == null || !requesterId.equals(requestedTeam.getCaptain().getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Prosbe o zapis druzyny moze wyslac tylko jej kapitan");
            }
            requireTeamDoesNotIncludeOrganizer(tournament, requestedTeam);
            if (participants.existsByTournamentIdAndTeamId(tournamentId, req.teamId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Druzyna jest juz zapisana do turnieju");
            }
            existing = requests.findByTournamentIdAndTeamId(tournamentId, req.teamId()).orElse(null);
        }

        if (existing != null) {
            if (existing.getStatus() != RegistrationRequestStatus.REJECTED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Prosba o zapis juz istnieje");
            }
            existing.setRequester(requester);
            existing.setStatus(RegistrationRequestStatus.PENDING);
            return RegistrationRequestResponse.from(existing);
        }

        return RegistrationRequestResponse.from(
                requests.save(new RegistrationRequest(tournament, requester, requestedUser, requestedTeam)));
    }

    @Transactional(readOnly = true)
    public List<RegistrationRequestResponse> forTournament(Long tournamentId, Long currentUserId) {
        requireOrganizer(tournamentId, currentUserId);
        return requests.findByTournamentIdOrderByIdAsc(tournamentId).stream()
                .map(RegistrationRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RegistrationRequestResponse> mine(Long requesterId) {
        return requests.findByRequesterIdOrderByIdDesc(requesterId).stream()
                .map(RegistrationRequestResponse::from)
                .toList();
    }

    @Transactional
    public RegistrationRequestResponse decide(Long requestId, Long currentUserId,
                                              RegistrationRequestStatus decision) {
        RegistrationRequest request = requests.findWithDetailsById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Nie znaleziono prosby o zapis"));
        Long tournamentId = request.getTournament().getId();
        requireOrganizer(tournamentId, currentUserId);

        if (request.getStatus() != RegistrationRequestStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Prosba zostala juz rozpatrzona");
        }

        if (decision == RegistrationRequestStatus.ACCEPTED) {
            Tournament tournament = tournaments.findByIdForUpdate(tournamentId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Nie znaleziono turnieju"));
            requireRegistrationOpen(tournament);
            requireAvailableSlot(tournamentId, tournament.getMaxParticipants());
            if (request.getUser() != null) {
                requireNotOrganizer(tournament, request.getUser().getId());
                if (participants.existsByTournamentIdAndUserId(tournamentId, request.getUser().getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Gracz jest juz zapisany do turnieju");
                }
                participants.save(Participant.ofUser(tournament, request.getUser()));
            } else {
                requireTeamDoesNotIncludeOrganizer(tournament, request.getTeam());
                if (participants.existsByTournamentIdAndTeamId(tournamentId, request.getTeam().getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Druzyna jest juz zapisana do turnieju");
                }
                participants.save(Participant.ofTeam(tournament, request.getTeam()));
            }
        }
        request.setStatus(decision);
        return RegistrationRequestResponse.from(request);
    }

    private Tournament findTournament(Long tournamentId) {
        return tournaments.findById(tournamentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono turnieju"));
    }

    private AppUser findUser(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono uzytkownika"));
    }

    private Team findTeam(Long teamId) {
        return teams.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono druzyny"));
    }

    private void requireRegistrationOpen(Tournament tournament) {
        if (tournament.getStatus() != TournamentStatus.REGISTRATION) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Zapisy do turnieju nie sa otwarte");
        }
    }

    private void requireAvailableSlot(Long tournamentId, Integer maxParticipants) {
        if (participants.countByTournamentId(tournamentId) >= maxParticipants) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Turniej osiagnal limit uczestnikow");
        }
    }

    private void requirePlayer(AppUser user) {
        if (user.getRole() != Role.PLAYER_ORGANIZER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tylko gracz moze wyslac prosbe o zapis");
        }
    }

    private void requireNotOrganizer(Tournament tournament, Long userId) {
        if (tournament.getOrganizer().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Organizator nie moze uczestniczyc we wlasnym turnieju");
        }
    }

    private void requireTeamDoesNotIncludeOrganizer(Tournament tournament, Team team) {
        Long organizerId = tournament.getOrganizer().getId();
        if (team.getMembers().stream().anyMatch(member -> organizerId.equals(member.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Druzyna organizatora nie moze uczestniczyc w jego turnieju");
        }
    }

    private void requireOrganizer(Long tournamentId, Long userId) {
        if (!access.isOrganizer(tournamentId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tylko organizator turnieju moze rozpatrywac prosby");
        }
    }
}
