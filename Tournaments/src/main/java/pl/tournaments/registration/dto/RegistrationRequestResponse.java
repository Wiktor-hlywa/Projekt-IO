package pl.tournaments.registration.dto;

import pl.tournaments.registration.RegistrationRequest;
import pl.tournaments.registration.RegistrationRequestStatus;

public record RegistrationRequestResponse(
        Long id,
        Long tournamentId,
        String tournamentName,
        Long requesterId,
        String nickname,
        Long userId,
        Long teamId,
        String teamName,
        RegistrationRequestStatus status
) {
    public static RegistrationRequestResponse from(RegistrationRequest request) {
        return new RegistrationRequestResponse(
                request.getId(),
                request.getTournament().getId(),
                request.getTournament().getName(),
                request.getRequester().getId(),
                request.getRequester().getNickname(),
                request.getUser() == null ? null : request.getUser().getId(),
                request.getTeam() == null ? null : request.getTeam().getId(),
                request.getTeam() == null ? null : request.getTeam().getName(),
                request.getStatus()
        );
    }
}
