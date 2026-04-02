package com.ticketwar.backend.game.docs;

import com.ticketwar.backend.game.dto.GameListResponseDto;
import com.ticketwar.backend.game.dto.SeatListResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;

@Tag(name = "경기/좌석 조회 API", description = "경기 목록과 경기별 좌석 상태를 조회합니다.")
public interface GameApiDocs {

    @Operation(summary = "경기 목록 조회", description = "시작 시각 오름차순으로 경기 목록을 조회합니다.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "경기 목록 조회 성공",
                    content = @Content(
                            schema = @Schema(implementation = GameListResponseDto.class),
                            examples = @ExampleObject(value = GameSwaggerExamples.GAME_LIST_SUCCESS)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(value = GameSwaggerExamples.INTERNAL_SERVER_ERROR)
                    )
            )
    })
    ResponseEntity<GameListResponseDto> getGames();

    @Operation(summary = "경기별 좌석 조회", description = "특정 경기의 좌석 목록과 현재 상태를 조회합니다.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "좌석 목록 조회 성공",
                    content = @Content(
                            schema = @Schema(implementation = SeatListResponseDto.class),
                            examples = @ExampleObject(value = GameSwaggerExamples.SEAT_LIST_SUCCESS)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "경기 없음",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(value = GameSwaggerExamples.GAME_NOT_FOUND)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "서버 오류",
                    content = @Content(
                            schema = @Schema(implementation = ProblemDetail.class),
                            examples = @ExampleObject(value = GameSwaggerExamples.INTERNAL_SERVER_ERROR)
                    )
            )
    })
    ResponseEntity<SeatListResponseDto> getSeats(
            @Parameter(hidden = true)
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "경기 ID", example = "1")
            @PathVariable Long gameId
    );
}
