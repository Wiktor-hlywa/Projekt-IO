package pl.tournaments;

import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import pl.tournaments.team.Team;
import pl.tournaments.tournament.Match;
import pl.tournaments.tournament.Participant;
import pl.tournaments.tournament.Tournament;
import pl.tournaments.tournament.TournamentOpenness;
import pl.tournaments.tournament.TournamentStatus;
import pl.tournaments.tournament.TournamentType;
import pl.tournaments.user.AppUser;
import pl.tournaments.user.Role;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Pomocnicze fabryki obiektów testowych.
 * Encje nie mają setterów id (wartość nadaje baza), więc w testach jednostkowych
 * ustawiamy id refleksją. Dzięki temu testy nie potrzebują bazy danych.
 */
public final class TestData {

    private TestData() {
    }

    public static AppUser user(Long id, String nickname, Role role) {
        AppUser user = new AppUser(nickname, "Imie", "Nazwisko", "hash", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    public static Team team(Long id, String name, AppUser captain) {
        Team team = new Team(name, captain);
        ReflectionTestUtils.setField(team, "id", id);
        return team;
    }

    public static Tournament tournament(Long id, AppUser organizer, TournamentStatus status) {
        Tournament tournament = new Tournament("Turniej", LocalDate.of(2027, 1, 15), "Gliwice",
                organizer, TournamentType.INDIVIDUAL, 8, TournamentOpenness.OPEN);
        tournament.setStatus(status);
        ReflectionTestUtils.setField(tournament, "id", id);
        return tournament;
    }

    public static Participant participantOfUser(Long id, Tournament tournament, AppUser user) {
        Participant participant = Participant.ofUser(tournament, user);
        ReflectionTestUtils.setField(participant, "id", id);
        return participant;
    }

    public static Participant participantOfTeam(Long id, Tournament tournament, Team team) {
        Participant participant = Participant.ofTeam(tournament, team);
        ReflectionTestUtils.setField(participant, "id", id);
        return participant;
    }

    public static Match match(Long id, Tournament tournament, int round, int position) {
        Match match = new Match(tournament, round, position);
        ReflectionTestUtils.setField(match, "id", id);
        return match;
    }

    /** Sprawdza, że wywołanie rzuca ResponseStatusException z oczekiwanym kodem HTTP. */
    public static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call,
                                    HttpStatus expected) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) thrown).getStatusCode()).isEqualTo(expected);
    }
}
