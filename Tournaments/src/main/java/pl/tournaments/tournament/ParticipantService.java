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
        Tournament t = getTournament(tournamentId);
        AppUser u = getAppUser(userId);

        requireRegistrable(t);

        requirePlayer(u);
        requireNotRegisteredToTournament(tournamentId, userId);

        participantRepo.save(Participant.ofUser(t, u));
    }

    @Transactional
    public void registerTeam(Long tournamentId, Long teamId) { // Jeśli rejestruję drużynę, to nie wszyscy członkowie grają w turnieju
        Tournament t = getTournament(tournamentId);
        Team team = getTeam(teamId);

        requireRegistrable(t);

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

    private Team getTeam(Long teamId) {
        return teamRepo.findById(teamId).orElseThrow(() -> new IllegalArgumentException("Nie znaleziono drużyny"));
    }

    private AppUser getAppUser(Long userId) {
        return userRepo.findById(userId).orElseThrow(() -> new IllegalArgumentException("Nie znaleziono użytkownika"));
    }

    private void requireRegistrable(Tournament t) {
        if (t.getStatus() != TournamentStatus.REGISTRATION) {
            throw new IllegalArgumentException("Nie można zarejestrować gracza do turnieju, który nie jest w fazie rejestracji");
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