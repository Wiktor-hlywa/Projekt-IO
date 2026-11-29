package pl.tournaments.tournament;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MatchRepository extends JpaRepository<Match, Long> {

    @EntityGraph(attributePaths = {
            "participant1", "participant1.user", "participant1.team",
            "participant2", "participant2.user", "participant2.team",
            "winner", "winner.user", "winner.team"
    })
    List<Match> findByTournamentIdOrderByRoundAscPositionAsc(Long tournamentId);

    Optional<Match> findByTournamentIdAndRoundAndPosition(Long tournamentId, Integer round, Integer position);

    boolean existsByTournamentId(Long tournamentId);
}
