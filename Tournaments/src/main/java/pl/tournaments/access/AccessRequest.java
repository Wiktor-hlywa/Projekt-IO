package pl.tournaments.access;

import jakarta.persistence.*;
import pl.tournaments.tournament.Tournament;
import pl.tournaments.user.AppUser;

@Entity
@Table(name = "access_requests")
public class AccessRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccessRequestStatus status = AccessRequestStatus.PENDING;

    protected AccessRequest() {}

    public AccessRequest(Tournament tournament, AppUser user) {
        this.tournament = tournament;
        this.user = user;
    }

    public Long getId() { return id; }
    public Tournament getTournament() { return tournament; }
    public AppUser getUser() { return user; }
    public AccessRequestStatus getStatus() { return status; }
    public void setStatus(AccessRequestStatus status) { this.status = status; }
}
