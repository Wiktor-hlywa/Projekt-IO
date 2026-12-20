package pl.tournaments.tournament;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

public interface TournamentRepository extends JpaRepository<Tournament, Long> {

    @EntityGraph(attributePaths = "organizer")
    List<Tournament> findAllByOrderByIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Tournament t where t.id = :tournamentId")
    Optional<Tournament> findByIdForUpdate(@Param("tournamentId") Long tournamentId);

    boolean existsByIdAndOrganizerId(Long id, Long organizerId);

    boolean existsByOrganizerId(Long organizerId);

    @Query("select m.tournament.id from Match m where m.id = :matchId")
    Optional<Long> findTournamentIdByMatchId(@Param("matchId") Long matchId);
}
