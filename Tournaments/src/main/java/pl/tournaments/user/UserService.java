package pl.tournaments.user;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import pl.tournaments.access.AccessRequestRepository;
import pl.tournaments.registration.RegistrationRequestRepository;
import pl.tournaments.team.TeamRepo;
import pl.tournaments.tournament.TournamentRepository;
import pl.tournaments.user.dto.RegisterRequest;
import pl.tournaments.user.dto.UserResponse;

@Service
public class UserService {

    private final AppUserRepository repo;
    private final PasswordEncoder encoder;
    private final TournamentRepository tournaments;
    private final TeamRepo teams;
    private final AccessRequestRepository accessRequests;
    private final RegistrationRequestRepository registrationRequests;

    public UserService(AppUserRepository repo, PasswordEncoder encoder, TournamentRepository tournaments,
                       TeamRepo teams, AccessRequestRepository accessRequests,
                       RegistrationRequestRepository registrationRequests){
        this.encoder = encoder;
        this.repo = repo;
        this.tournaments = tournaments;
        this.teams = teams;
        this.accessRequests = accessRequests;
        this.registrationRequests = registrationRequests;
    }
    private AppUser getUser(Long id){
        return repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Użytkownik o id " + id + " zaginął w akcji - nie ma go w bazie"));
    }
    @Transactional
    public UserResponse register(RegisterRequest req) {
        if (repo.existsByNickname(req.nickname())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Nick \"" + req.nickname() + "\" jest już zajęty - ktoś był szybszy!");
        }
        String passwordHash = encoder.encode(req.password());
        Role role = Boolean.TRUE.equals(req.observer()) ? Role.OBSERVER : Role.PLAYER_ORGANIZER;
        AppUser registrated = new AppUser(req.nickname(),
                req.firstName(),
                req.lastName(),
                passwordHash,
                role);
        AppUser saved = repo.save(registrated);
        return UserResponse.from(saved);
    }
    @Transactional(readOnly = true)
    public UserResponse getById(Long id){
        return UserResponse.from(this.getUser(id));
    }
    @Transactional(readOnly = true)
    public List<UserResponse> findAll(){
        return repo.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }
    @Transactional
    public UserResponse changeRole(Long userId, Role newRole){
        AppUser user = this.getUser(userId);
        user.setRole(newRole);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse updateProfile(Long userId, String firstName, String lastName){
        AppUser user = this.getUser(userId);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        return UserResponse.from(user);
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword){
        AppUser user = this.getUser(userId);
        if (!encoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Aktualne haslo jest nieprawidlowe");
        }
        user.setPasswordHash(encoder.encode(newPassword));
    }

    // reset hasla przez admina - bez podawania starego hasla
    @Transactional
    public void resetPassword(Long userId, String newPassword){
        AppUser user = this.getUser(userId);
        user.setPasswordHash(encoder.encode(newPassword));
    }

    // konta nie da sie usunac, dopoki uzytkownik organizuje turniej, jest kapitanem albo jest zapisany do turnieju
    @Transactional
    public void deleteAccount(Long userId){
        AppUser user = this.getUser(userId);
        if (tournaments.existsByOrganizerId(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nie mozna usunac konta: uzytkownik organizuje turniej");
        }
        if (teams.existsByCaptainId(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nie mozna usunac konta: uzytkownik jest kapitanem druzyny");
        }
        if (repo.isRegisteredInAnyTournament(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nie mozna usunac konta: uzytkownik jest zapisany do turnieju");
        }
        accessRequests.removeAllOfUser(userId);
        registrationRequests.deleteByRequesterId(userId);
        teams.removeUserFromAllTeams(userId);
        repo.delete(user);
    }

    // usuniecie uzytkownika przez admina - te same blokady co przy usuwaniu wlasnego konta
    @Transactional
    public void deleteUser(Long userId, Long currentUserId){
        if (userId.equals(currentUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Swoje konto usuniesz w ustawieniach konta");
        }
        this.deleteAccount(userId);
    }


}
