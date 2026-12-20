package pl.tournaments.tournament;

import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import pl.tournaments.team.Team;
import pl.tournaments.team.TeamRepo;
import pl.tournaments.tournament.dto.ParticipantResponse;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.AppUserRepository;
import pl.tournaments.user.Role;
import pl.tournaments.tournament.TournamentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ParticipantService {
    private final ParticipantRepo participantRepo;
    private final TournamentRepository tournamentRepo;
    private final AppUserRepository userRepo;
    private final TeamRepo teamRepo;

    public ParticipantService(ParticipantRepo participantRepo, TournamentRepository tournamentRepo, AppUserRepository userRepo, TeamRepo teamRepo) {
        this.participantRepo = participantRepo;
        this.tournamentRepo = tournamentRepo;
        this.userRepo = userRepo;
        this.teamRepo = teamRepo;
    }

    @Transactional 
    public void registerPlayer(Long tournamentId, Long userId) {        
        Tournament t = getTournamentForUpdate(tournamentId);
        AppUser u = getAppUser(userId);

        requireRegistrable(t);
        requireType(t, TournamentType.INDIVIDUAL);

        requirePlayer(u);
        requireNotOrganizer(t, userId);
        requireNotRegisteredToTournament(tournamentId, userId);
        requireAvailableSlot(tournamentId, t.getMaxParticipants());

        participantRepo.save(Participant.ofUser(t, u));
    }

    @Transactional
    public void registerSelfPlayer(Long tournamentId, Long userId) {
        Tournament t = getTournamentForUpdate(tournamentId);
        requireRegistrable(t);
        requireType(t, TournamentType.INDIVIDUAL);
        if (t.getOpenness() != TournamentOpenness.OPEN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Turniej jest zamkniety — wyslij prosbe o zapis");
        }

        AppUser user = getAppUser(userId);
        requirePlayer(user);
        requireNotOrganizer(t, userId);
        requireNotRegisteredToTournament(tournamentId, userId);
        requireAvailableSlot(tournamentId, t.getMaxParticipants());
        participantRepo.save(Participant.ofUser(t, user));
    }

    @Transactional
    public void registerTeam(Long tournamentId, Long teamId, Long actorId, Role actorRole) {
        Tournament t = getTournamentForUpdate(tournamentId);
        Team team = getTeam(teamId);

        requireRegistrable(t);
        requireType(t, TournamentType.TEAM);
        boolean organizer = actorRole == Role.ADMIN || t.getOrganizer().getId().equals(actorId);
        boolean captain = team.getCaptain() != null && team.getCaptain().getId().equals(actorId);
        if (!organizer && !captain) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tylko kapitan druzyny lub organizator moze zapisac druzyne");
        }
        requireTeamDoesNotIncludeOrganizer(t, team);
        if (!organizer && t.getOpenness() != TournamentOpenness.OPEN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Turniej jest zamkniety — kapitan musi wyslac prosbe o zapis");
        }
        if (participantRepo.existsByTournamentIdAndTeamId(tournamentId, teamId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Druzyna jest juz zapisana do turnieju");
        }
        requireAvailableSlot(tournamentId, t.getMaxParticipants());

        participantRepo.save(Participant.ofTeam(t, team));
    }

    @Transactional
    public List<ParticipantResponse> findByTournamentId(Long tournamentId) {
        return participantRepo.findByTournamentId(tournamentId).stream()
                .map(ParticipantResponse::from)
                .toList();
    }

    @Transactional
    public void withdraw(Long tournamentId, Long userId) {
        Participant p = participantRepo.findByTournamentIdAndUserId(tournamentId, userId)
        .orElseThrow(() -> new IllegalArgumentException("Gracz nie jest zapisany do turnieju"));

        participantRepo.delete(p);  // Tutaj usuniemy uczestnika z turnieju, więc w trakcie generowania drabinki będą problemy, bo nie będzie uczestnika. Lepiej ustawić enuma na withdrawn i filtrować w drabince tylko aktywnych uczestników
    }

    private Tournament getTournament(Long tournamentId) {
        return tournamentRepo.findById(tournamentId).orElseThrow(() -> new IllegalArgumentException("Nie znaleziono turnieju"));
    }

    private Tournament getTournamentForUpdate(Long tournamentId) {
        return tournamentRepo.findByIdForUpdate(tournamentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nie znaleziono turnieju"));
    }

    private Team getTeam(Long teamId) {
        return teamRepo.findById(teamId).orElseThrow(() -> new IllegalArgumentException("Nie znaleziono drużyny"));
    }

    private AppUser getAppUser(Long userId) {
        return userRepo.findById(userId).orElseThrow(() -> new IllegalArgumentException("Nie znaleziono użytkownika"));
    }

    private void requireRegistrable(Tournament t) {
        if (t.getStatus() != TournamentStatus.REGISTRATION) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Nie mozna zapisac do turnieju, ktory nie jest w fazie rejestracji");
        }
    }

    private void requireType(Tournament tournament, TournamentType type) {
        if (tournament.getType() != type) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nieprawidlowy typ uczestnika turnieju");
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

    private void requireAvailableSlot(Long tournamentId, Integer maxParticipants) {
        if (participantRepo.countByTournamentId(tournamentId) >= maxParticipants) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Turniej osiagnal limit uczestnikow");
        }
    }

    private void requireNotRegisteredToTournament(Long tournamentId, Long userId) {
        if (participantRepo.existsByTournamentIdAndUserId(tournamentId, userId)) {
            throw new IllegalArgumentException("Gracz jest już zapisany do turnieju");
        }
    }

    private void requirePlayer(AppUser u) {
        if (u.getRole() != Role.PLAYER_ORGANIZER) {
            throw new IllegalArgumentException("Nie można zapisać użytkownika, który nie jest graczem");
        }
    }
}