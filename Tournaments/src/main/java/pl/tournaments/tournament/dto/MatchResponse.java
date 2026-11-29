package pl.tournaments.tournament.dto;

public record MatchResponse(
        Long id,
        Integer round,
        Integer position,
        Long participant1Id,
        String participant1Name,
        Long participant2Id,
        String participant2Name,
        Long winnerId,
        String winnerName
) {
}