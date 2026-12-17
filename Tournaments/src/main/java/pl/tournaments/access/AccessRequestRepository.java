package pl.tournaments.access;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccessRequestRepository extends JpaRepository<AccessRequest, Long> {
    Optional<AccessRequest> findByTournamentIdAndUserId(Long tournamentId, Long userId);

    List<AccessRequest> findByTournamentIdOrderByIdAsc(Long tournamentId);

    List<AccessRequest> findByUserIdOrderByIdDesc(Long userId);

    boolean existsByTournamentIdAndUserIdAndStatus(Long tournamentId, Long userId, AccessRequestStatus status);

    @Modifying
    @Query("delete from AccessRequest r where r.user.id = :userId")
    void removeAllOfUser(@Param("userId") Long userId);
}
