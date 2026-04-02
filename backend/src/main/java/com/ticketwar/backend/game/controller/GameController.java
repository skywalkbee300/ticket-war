package com.ticketwar.backend.game.controller;

import com.ticketwar.backend.game.docs.GameApiDocs;
import com.ticketwar.backend.game.dto.GameListResponseDto;
import com.ticketwar.backend.game.dto.SeatListResponseDto;
import com.ticketwar.backend.game.service.GameQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/games")
public class GameController implements GameApiDocs {

    private final GameQueryService gameQueryService;

    public GameController(GameQueryService gameQueryService) {
        this.gameQueryService = gameQueryService;
    }

    @GetMapping
    @Override
    public ResponseEntity<GameListResponseDto> getGames() {
        return ResponseEntity.ok(gameQueryService.getGames());
    }

    @GetMapping("/{gameId}/seats")
    @Override
    public ResponseEntity<SeatListResponseDto> getSeats(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long gameId
    ) {
        return ResponseEntity.ok(gameQueryService.getSeats(gameId, userId));
    }
}
