package com.checkers.controller;

import com.checkers.database.GameDAO;
import com.checkers.database.MoveDAO;
import com.checkers.websocket.GameSessionManager;
import com.checkers.variants.GameFactory;
import com.checkers.variants.VariantRegistry;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GameControllerLocalPersistenceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @ParameterizedTest
    @ValueSource(strings = {"AMERICAN", "INTERNATIONAL"})
    void completedLocalGameSavesMovesAndReturnsItsDatabaseId(String variantId) throws Exception {
        GameSessionManager sessionManager = new GameSessionManager(new GameFactory(VariantRegistry.defaults()));
        GameController controller = new GameController(sessionManager);
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("userId")).thenReturn(17L);
        Map<String, Object> request = objectMapper.readValue("""
                {
                  "variantId": "%s",
                  "opponent": "AI",
                  "result": "RED_WON",
                  "winnerPlayer": 1,
                  "moves": [
                    {
                      "start": 40,
                      "end": 33,
                      "fromRow": 5,
                      "fromCol": 0,
                      "toRow": 4,
                      "toCol": 1,
                      "gameState": "RED_WON"
                    }
                  ]
                }
                """.formatted(variantId), new TypeReference<>() {});

        try (var gameDatabase = mockStatic(GameDAO.class);
             var moveDatabase = mockStatic(MoveDAO.class)) {
            gameDatabase.when(() -> GameDAO.createGame(
                    anyString(), eq(variantId))).thenReturn(91L);
            gameDatabase.when(() -> GameDAO.registerPlayer(91L, 17L, 1))
                    .thenReturn(true);
            moveDatabase.when(() -> MoveDAO.saveMove(
                    eq(91L), eq(17L), eq(1), anyMap())).thenReturn(true);
            gameDatabase.when(() -> GameDAO.completeGame(91L, 17L))
                    .thenReturn(true);

            var response = controller.completeLocalGame(request, session);

            assertEquals(200, response.getStatusCode().value());
            Map<?, ?> body = (Map<?, ?>) response.getBody();
            assertEquals(91L, body.get("databaseGameId"));
            assertEquals("COMPLETED", body.get("status"));
            gameDatabase.verify(() -> GameDAO.completeGame(91L, 17L));
            moveDatabase.verify(() -> MoveDAO.saveMove(
                    eq(91L), eq(17L), eq(1), anyMap()));
        }
    }

    @Test
    void completedLocalGameRequiresLogin() throws Exception {
        GameController controller = new GameController(
                mock(GameSessionManager.class));
        HttpSession session = mock(HttpSession.class);

        try (var gameDatabase = mockStatic(GameDAO.class);
             var moveDatabase = mockStatic(MoveDAO.class)) {
            var response = controller.completeLocalGame(
                    Map.of(), session);

            assertEquals(401, response.getStatusCode().value());
            gameDatabase.verifyNoInteractions();
            moveDatabase.verifyNoInteractions();
        }
    }

    @Test
    void completedLocalGameNormalizesInternationalDraughtsDisplayName() throws Exception {
        GameSessionManager sessionManager = new GameSessionManager(
                new GameFactory(VariantRegistry.defaults()));
        GameController controller = new GameController(sessionManager);
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute("userId")).thenReturn(17L);

        Map<String, Object> request = Map.of(
                "variantId", "INTERNATIONAL",
                "opponent", "AI",
                "result", "RED_WON",
                "winnerPlayer", 1,
                "moves", List.of(Map.of(
                        "start", 61,
                        "end", 50,
                        "gameState", "RED_WON")));

        try (var gameDatabase = mockStatic(GameDAO.class);
             var moveDatabase = mockStatic(MoveDAO.class)) {
            gameDatabase.when(() -> GameDAO.createGame(
                    anyString(), eq("INTERNATIONAL"))).thenReturn(91L);
            gameDatabase.when(() -> GameDAO.registerPlayer(91L, 17L, 1))
                    .thenReturn(true);
            moveDatabase.when(() -> MoveDAO.saveMove(
                    eq(91L), eq(17L), eq(1), anyMap())).thenReturn(true);
            gameDatabase.when(() -> GameDAO.completeGame(91L, 17L))
                    .thenReturn(true);

            var response = controller.completeLocalGame(request, session);

            assertEquals(200, response.getStatusCode().value());
            gameDatabase.verify(() -> GameDAO.createGame(
                    anyString(), eq("INTERNATIONAL")));
        }
    }
}
