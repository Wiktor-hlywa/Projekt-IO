package pl.tournaments.access.dto;

import pl.tournaments.access.AccessRequest;

public record AccessRequestResponse(
        Long id,
        Long tournamentId,
        String tournamentName,
        Long userId,
        String nickname,
        String status
) {
    public static AccessRequestResponse from(AccessRequest r) {
        return new AccessRequestResponse(
                r.getId(),
                r.getTournament().getId(),
                r.getTournament().getName(),
                r.getUser().getId(),
                r.getUser().getNickname(),
                r.getStatus().name()
        );
    }
}
