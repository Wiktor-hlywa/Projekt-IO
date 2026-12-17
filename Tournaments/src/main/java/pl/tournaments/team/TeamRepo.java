package pl.tournaments.team;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TeamRepo extends JpaRepository<Team, Long> {
    boolean existsByName(String name);
    Optional<Team> findByName(String name);

    // czy uzytkownik jest czlonkiem druzyny zapisanej do turnieju
    @Query("select case when count(p) > 0 then true else false end " +
            "from Participant p join p.team t join t.members m " +
            "where p.tournament.id = :tournamentId and m.id = :userId")
    boolean isMemberOfRegisteredTeam(@Param("tournamentId") Long tournamentId, @Param("userId") Long userId);
}
