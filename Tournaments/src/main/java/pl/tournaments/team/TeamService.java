package pl.tournaments.team;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pl.tournaments.team.dto.CreateTeamRequest;
import pl.tournaments.team.dto.TeamResponse;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.AppUserRepository;
import pl.tournaments.user.dto.UserResponse;

import java.util.List;

@Service
public class TeamService {
    private final TeamRepo repoTeam;
    private final AppUserRepository repoUser;

    private AppUser getUser(Long id){
        return repoUser.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Nie ma takiego gracza - szukaliśmy nawet pod dywanem"));
    }

    private Team getTeam(Long id){
        return repoTeam.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Nie ma takiej drużyny - chyba poszła na wagary"));
    }

    public TeamService(TeamRepo repoTeam, AppUserRepository repoUser){
        this.repoTeam = repoTeam;
        this.repoUser = repoUser;
    }

    @Transactional
    public TeamResponse create(CreateTeamRequest req, Long captainId){
        if(repoTeam.existsByName(req.name())){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Drużyna o tej nazwie już istnieje - czas na odrobinę kreatywności");

        }
        AppUser captain = getUser(captainId);
        Team createdTeam = new Team(req.name(), captain);
        createdTeam.getMembers().add(captain);
        repoTeam.save(createdTeam);
        return TeamResponse.from(createdTeam);
    }

    @Transactional(readOnly = true)
    public TeamResponse getById(Long id){
        return TeamResponse.from(getTeam(id));
    }

    @Transactional
    public TeamResponse addMember(Long teamId, Long userId, Long currentUserId){
        this.requireCaptain(getTeam(teamId), currentUserId);
        Team team = getTeam(teamId);
        if (repoTeam.isRegisteredInOrganizersTournament(teamId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Organizator nie moze dolaczyc do druzyny zapisanej do jego turnieju");
        }
        if(!team.getMembers().add(getUser(userId))){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ten gracz już jest w drużynie - klonowania jeszcze nie obsługujemy");
        }
        return TeamResponse.from(team);

    }

    @Transactional
    public TeamResponse removeMember(Long teamId, Long userId, Long currentUserId){
        this.requireCaptain(getTeam(teamId), currentUserId);
        Team team = getTeam(teamId);
        if(team.getCaptain() != null &&team.getCaptain().getId().equals(userId)){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Kapitan schodzi ze statku ostatni - nie można usunąć kapitana z drużyny");
        }
        if(!team.getMembers().remove(getUser(userId))){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tego gracza nie ma w drużynie - trudno wyrzucić kogoś, kogo nie ma");

        }
        return TeamResponse.from(team);
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> findAll(){
        return repoTeam.findAll().stream()
                .map(TeamResponse::from)
                .toList();
    }

    private void requireCaptain(Team team, Long currentUserId){
        if(team.getCaptain() == null || !team.getCaptain().getId().equals(currentUserId)){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tylko kapitan może wydawać rozkazy w tej drużynie");
        }
    }


}
