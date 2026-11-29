package pl.tournaments.tournament;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.Version;
import pl.tournaments.tournament.dto.CreateTournamentRequest;
import pl.tournaments.tournament.dto.TournamentResponse;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.AppUserRepository;
import pl.tournaments.user.Role;

import java.util.List;

@Service
public class TournamentService {

    private final TournamentRepository tournaments;
    private final AppUserRepository users;
    private final BracketService bracketService;

    public TournamentService(TournamentRepository tournaments, AppUserRepository users, BracketService bracketService) {
        this.tournaments = tournaments;
        this.users = users;
        this.bracketService = bracketService;
    }

    @Transactional
    public TournamentResponse create(CreateTournamentRequest req) {
        AppUser organizer = users.findById(req.organizerId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Brak uzytkownika o id " + req.organizerId()));

        if (organizer.getRole() != Role.ORGANIZER && organizer.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Tylko organizator lub admin moze tworzyc turnieje");
        }

        Tournament tournament = new Tournament(
                req.name(), req.startDate(), req.location(),
                organizer, req.type(), req.maxParticipants());

        return TournamentResponse.from(tournaments.save(tournament));
    }

    @Transactional 
    public void update() {
        // idk
    }

    @Transactional
    public void openRegistration(Long tournamentId) {
        Tournament tournament = tournaments.findById(tournamentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Brak turnieju o id " + tournamentId));

        requireStatusDraft(tournament);
        
        tournament.setStatus(TournamentStatus.REGISTRATION);
    }

    @Transactional 
    public void start(Long tournamentId) {
        Tournament tournament = tournaments.findById(tournamentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Brak turnieju o id " + tournamentId));

        requireStatusRegistration(tournament);

        bracketService.generate(tournament); // Tutaj generujemy drabinkę, czyli tworzymy mecze i zapisujemy je do bazy danych, Musimy być już po rejestracji !!!
    }

    @Transactional
    public void delete(Long tournamentId) {
        Tournament tournament = tournaments.findById(tournamentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Brak turnieju o id " + tournamentId));

        tournaments.delete(tournament); // Powinno też usunąć wszystkie powiązane encje, czyli dodać cascade = CascadeType.ALL w encjach powiązanych z Tournament (mecze i uczestników)
    }

    @Transactional(readOnly = true)
    public List<TournamentResponse> findAll() {
        return tournaments.findAllByOrderByIdDesc().stream()
                .map(TournamentResponse::from)
                .toList();
    }

    private void requireStatusDraft(Tournament tournament) {
        if (tournament.getStatus() != TournamentStatus.DRAFT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Mozna otworzyc rejestracje tylko dla turnieju w statusie DRAFT");
        }
    }

    private void requireStatusRegistration(Tournament tournament) {
        if (tournament.getStatus() != TournamentStatus.REGISTRATION) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Mozna rozpocząć turniej tylko w statusie REGISTRATION");
        }
    }
}
