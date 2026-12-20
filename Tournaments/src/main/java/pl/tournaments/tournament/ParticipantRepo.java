package pl.tournaments.tournament;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ParticipantRepo extends JpaRepository<Participant, Long> {
    @EntityGraph(attributePaths = {"tournament", "tournament.organizer"})
    List<Participant> findByUserIdOrderByTournamentIdDesc(Long userId);

    @EntityGraph(attributePaths = {"tournament", "tournament.organizer"})
    List<Participant> findByTeamIdOrderByTournamentIdDesc(Long teamId);

    @EntityGraph(attributePaths = {"tournament", "user"})
    public Optional<Participant> findByTournamentIdAndUserId(Long tournamentId, Long userId);

    public boolean existsByTournamentIdAndUserId(Long tournamentId, Long userId);

    boolean existsByTournamentIdAndTeamId(Long tournamentId, Long teamId);

    long countByTournamentId(Long tournamentId);

    @EntityGraph(attributePaths = {"user", "team"})
    List<Participant> findByTournamentId(Long tournamentId);
}