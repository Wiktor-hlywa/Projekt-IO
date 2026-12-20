package pl.tournaments.registration;

import jakarta.persistence.*;
import pl.tournaments.team.Team;
import pl.tournaments.tournament.Tournament;
import pl.tournaments.user.AppUser;

@Entity
@Table(name = "registration_requests")
public class RegistrationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private AppUser requester;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private AppUser user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RegistrationRequestStatus status = RegistrationRequestStatus.PENDING;

    protected RegistrationRequest() {}

    public RegistrationRequest(Tournament tournament, AppUser requester, AppUser user, Team team) {
        this.tournament = tournament;
        this.requester = requester;
        this.user = user;
        this.team = team;
    }

    public Long getId() { return id; }
    public Tournament getTournament() { return tournament; }
    public AppUser getRequester() { return requester; }
    public AppUser getUser() { return user; }
    public Team getTeam() { return team; }
    public RegistrationRequestStatus getStatus() { return status; }
    public void setRequester(AppUser requester) { this.requester = requester; }
    public void setStatus(RegistrationRequestStatus status) { this.status = status; }
}
