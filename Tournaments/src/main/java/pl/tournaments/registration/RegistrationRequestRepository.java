package pl.tournaments.registration;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RegistrationRequestRepository extends JpaRepository<RegistrationRequest, Long> {
    @EntityGraph(attributePaths = {"tournament", "requester", "user", "team"})
    List<RegistrationRequest> findByTournamentIdOrderByIdAsc(Long tournamentId);

    @EntityGraph(attributePaths = {"tournament", "requester", "user", "team"})
    List<RegistrationRequest> findByRequesterIdOrderByIdDesc(Long requesterId);

    @EntityGraph(attributePaths = {"tournament", "requester", "user", "team"})
    Optional<RegistrationRequest> findWithDetailsById(Long id);

    Optional<RegistrationRequest> findByTournamentIdAndUserIdAndTeamIsNull(Long tournamentId, Long userId);

    Optional<RegistrationRequest> findByTournamentIdAndTeamId(Long tournamentId, Long teamId);

    @Modifying
    @Query("delete from RegistrationRequest r where r.requester.id = :requesterId")
    void deleteByRequesterId(@Param("requesterId") Long requesterId);
}
