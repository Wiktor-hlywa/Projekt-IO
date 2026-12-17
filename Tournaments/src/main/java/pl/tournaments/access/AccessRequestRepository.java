package pl.tournaments.access;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, Long> {
    Optional<AccessRequest> findByTournamentIdAndUserId(Long tournamentId, Long userId);

    List<AccessRequest> findByTournamentIdOrderByIdAsc(Long tournamentId);

    List<AccessRequest> findByUserIdOrderByIdDesc(Long userId);

    boolean existsByTournamentIdAndUserIdAndStatus(Long tournamentId, Long userId, AccessRequestStatus status);
}
