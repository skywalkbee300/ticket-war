package com.ticketwar.backend.game.docs;

public final class GameSwaggerExamples {
    private GameSwaggerExamples() {
    }

    public static final String GAME_LIST_SUCCESS = """
            {
              "games": [
                {
                  "gameId": 1,
                  "homeTeam": "두산 베어스",
                  "awayTeam": "LG 트윈스",
                  "startsAt": "2026-04-10T18:30:00+09:00",
                  "stadiumName": "잠실 야구장"
                }
              ]
            }
            """;

    public static final String SEAT_LIST_SUCCESS = """
            {
              "gameId": 1,
              "seats": [
                {
                  "seatId": 101,
                  "section": "1루",
                  "rowLabel": "A",
                  "seatNumber": 5,
                  "grade": "R",
                  "price": 120000,
                  "status": "AVAILABLE"
                }
              ]
            }
            """;

    public static final String GAME_NOT_FOUND = """
            {
              "type": "urn:ticketwar:error:game-not-found",
              "title": "Not Found",
              "status": 404,
              "detail": "요청한 경기를 찾을 수 없습니다.",
              "instance": "/api/v1/games/9999/seats",
              "code": "GAME_NOT_FOUND",
              "traceId": "2d3a8b8d82d648dca8f7c71b4e7b1257"
            }
            """;

    public static final String INTERNAL_SERVER_ERROR = """
            {
              "type": "urn:ticketwar:error:common-internal-server-error",
              "title": "Internal Server Error",
              "status": 500,
              "detail": "서버 내부 오류가 발생했습니다.",
              "instance": "/api/v1/games",
              "code": "COMMON_INTERNAL_SERVER_ERROR",
              "traceId": "5dddf1fb0c274b4bad40a6847736933f"
            }
            """;
}
