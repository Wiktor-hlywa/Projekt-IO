package pl.tournaments.tournament.dto;

import pl.tournaments.team.Team;
import pl.tournaments.tournament.Participant;
import pl.tournaments.user.AppUser;

public record ParticipantResponse(
        Long id,
        Long userId,
        String nickname,
        Long teamId,
        String teamName
) {
    public static ParticipantResponse from(Participant participant) {
        AppUser user = participant.getUser();
        Team team = participant.getTeam();

        return new ParticipantResponse(
                participant.getId(),
                user == null ? null : user.getId(),
                user == null ? null : user.getNickname(),
                team == null ? null : team.getId(),
                team == null ? null : team.getName()
        );
    }
}
