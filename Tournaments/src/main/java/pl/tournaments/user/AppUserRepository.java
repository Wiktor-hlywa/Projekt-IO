package pl.tournaments.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    boolean existsByNickname(String nickname);
    Optional<AppUser> findByNickname(String nickname);

    List<AppUser> nickname(String nickname);

    @Query("select case when count(p) > 0 then true else false end from Participant p where p.user.id = :userId")
    boolean isRegisteredInAnyTournament(@Param("userId") Long userId);
}
