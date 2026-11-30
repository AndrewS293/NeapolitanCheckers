package com.checkers.websocket;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.checkers.logic.Board;
import com.checkers.logic.GameLogic;

// Add these imports:
import com.checkers.database.MoveDAO;
import com.checkers.database.GameDAO;
import com.checkers.logic.Move.MoveStep;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
// WebSocket handler for managing game connections and messages

public class GameWebSocketHandler extends TextWebSocketHandler {

    private final GameSessionManager sessionManager;

    private final ObjectMapper objectMapper;

    public GameWebSocketHandler(GameSessionManager sessionManager) {
        this.sessionManager = sessionManager;
        this.objectMapper = new ObjectMapper();
    }

// Sends a message to a specific WebSocket session
// Does nothing if the session is null or not open
// Logs an error if sending the message fails
    private void sendMessage(
            WebSocketSession session,
            WebSocketMessage message) {

        try {
            String json = objectMapper.writeValueAsString(message);

            session.sendMessage(
                    new TextMessage(json)
            );

        } catch (Exception e) {

            System.err.println(
                    "Error sending message to client "
                            + session.getId()
                            + ": "
                            + e.getMessage()
            );
        }
    }
// Broadcasts a message to all players in a specific game room
// Does nothing if the game room does not exist
// Logs an error if creating the WebSocket message fails
    private void broadcast(
            String gameId,
            String type,
            Integer player,
            String username,
            String message) {

        GameRoom room = sessionManager.getRoom(gameId);

        System.out.println(
            "BROADCAST CALLED: gameId=" + gameId
                + ", type=" + type
        );

        if (room == null) {
            System.err.println(
                "BROADCAST FAILED: room not found for " + gameId
            );
            return;
        }

        System.out.println(
            "BROADCAST ROOM: players=" + room.getPlayerCount()
                + ", status=" + room.getStatus()
                + ", player1=" + room.getPlayer1Username()
                + ", player2=" + room.getPlayer2Username()
        );

        WebSocketMessage webSocketMessage =
                new WebSocketMessage(
                        type,
                        gameId,
                        player,
                        room.getPlayerCount(),
                        room.getStatus().name(),
                        username,
                        message,
                        room.getDatabaseGameId()
                );

        String json;

        try {
            json = objectMapper.writeValueAsString(
                    webSocketMessage
            );
        } catch (Exception e) {
            System.err.println(
                    "Failed to create WebSocket message: "
                            + e.getMessage()
            );
            return;
        }
        System.out.println("BROADCAST JSON: " + json);
        sessionManager.sendToGame(gameId, json);
    }

    // Called when a new WebSocket connection is established
    @Override
    // Handles the event when a WebSocket connection is established
    // Adds the session to the session manager
    // Retrieves the game ID and username from the session attributes
    // Sends an error message and closes the session if the username or game ID is missing
    // Sends an error message and closes the session if the game room does not exist
    // Attempts to join the player to the game room and sends an error message if joining fails
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {

        sessionManager.addSession(session);

        String gameId = getGameId(session);

        String username = (String) session.getAttributes().get("username");

        if (username == null) {

            sendMessage(
                    session,
                    new WebSocketMessage(
                            "ERROR",
                            null,
                            null,
                            null,
                            null,
                            null,
                            "You must be logged in to join a game."
                    )
            );

            session.close();
            return;
        }

        if (gameId == null) {
            sendMessage(
                    session,
                    new WebSocketMessage(
                            "ERROR",
                            null,
                            null,
                            null,
                            null,
                            null,
                            "No game ID was provided."
                    )
            );
            session.close();
            return;
        }

        GameRoom room = sessionManager.getRoom(gameId);

        if (room == null) {
            sendMessage(
                    session,
                    new WebSocketMessage(
                            "ERROR",
                            gameId,
                            null,
                            null,
                            null,
                            null,
                            "Game not found: " + gameId
                    )
            );
            session.close();
            return;
        }

        boolean reconnecting = room.hasDisconnectedPlayer(username);
        boolean joined = sessionManager.joinRoom(gameId, session, username);

        if (!joined) {
            sendMessage(
                    session,
                    new WebSocketMessage(
                            "ERROR",
                            gameId,
                            null,
                            null,
                            null,
                            null,
                            "Unable to join game. The game may be full."
                    )
            );
            session.close();
            return;
        }

        int playerNumber = room.getPlayerNumber(session);

        if (playerNumber == 0) {
            session.close();
            return;
        }

        Object rawUserId = session.getAttributes().get("userId");
        if (!(rawUserId instanceof Number) || ((Number) rawUserId).longValue() <= 0) {
            sendMessage(session, new WebSocketMessage("ERROR", gameId, playerNumber,
                    room.getPlayerCount(), room.getStatus().name(), username,
                    "Your login session is missing a valid user ID."));
            session.close();
            return;
        }
        long connectedUserId = ((Number) rawUserId).longValue();
        if (!GameDAO.registerPlayer(room.getDatabaseGameId(), connectedUserId, playerNumber)) {
            sendMessage(session, new WebSocketMessage("ERROR", gameId, playerNumber,
                    room.getPlayerCount(), room.getStatus().name(), username,
                    "Your participation could not be saved. Please reconnect."));
            session.close();
            return;
        }
        room.setPlayerUserId(playerNumber, connectedUserId);
        // On the first join, recover the counter from persisted history rather
        // than assuming a new in-memory room always starts at move zero.
        if (room.getSavedMoveCount() == 0) {
            try { room.setSavedMoveCount(MoveDAO.getLastMoveNumber(room.getDatabaseGameId())); }
            catch (RuntimeException ex) {
                System.err.println("Could not initialize move counter for " + gameId + ": " + ex.getMessage());
                session.close();
                return;
            }
        }
        sessionManager.cancelReconnectTimeout(gameId, playerNumber);

        sendMessage(
            session,
            new WebSocketMessage(
                    "CONNECTED",
                    gameId,
                    playerNumber,
                    room.getPlayerCount(),
                    room.getStatus().name(),
                    username,
                    "Connected to game."
            )
        );

        if (reconnecting) {
            broadcast(
                    gameId,
                    "PLAYER_RECONNECTED",
                    playerNumber,
                    username,
                    username + " reconnected to the game."
            );
        } else {
            broadcast(
                    gameId,
                    "PLAYER_JOINED",
                    playerNumber,
                    username,
                    username + " joined the game."
            );
        }

        if (room.getStatus() == GameRoom.Status.ACTIVE) {
            broadcast(
                    gameId,
                    "GAME_STARTED",
                    null,
                    null,
                    "Game is now active. Both players are connected."
            );
            sessionManager.startGameTimer(
                    gameId, () -> handleTimerTick(gameId));
        }
    }

    private void handleTimerTick(String gameId) {
        GameRoom room = sessionManager.getRoom(gameId);
        if (room == null) {
            sessionManager.stopGameTimer(gameId);
            return;
        }

        int expiredPlayer;
        int winnerPlayer;
        Long winnerUserId;
        synchronized (room) {
            if (room.getStatus() != GameRoom.Status.ACTIVE) {
                return;
            }
            expiredPlayer = room.tickTimers();
            if (expiredPlayer == 0) {
                sendTimerUpdate(room);
                return;
            }

            winnerPlayer = expiredPlayer == 1 ? 2 : 1;
            int winnerColor = winnerPlayer == 1
                    ? GameLogic.RED_PLAYER : GameLogic.BLACK_PLAYER;
            room.getGameLogic().finishByTimeout(winnerColor);
            room.finish();
            winnerUserId = room.getUserId(winnerPlayer);
        }

        sessionManager.stopGameTimer(gameId);
        broadcast(gameId, "GAME_COMPLETING", winnerPlayer,
                room.getUsername(expiredPlayer),
                "Time expired. Saving the result...");
        boolean persisted = winnerUserId != null
                && GameDAO.completeGame(room.getDatabaseGameId(), winnerUserId);
        String winner = room.getUsername(winnerPlayer);
        sendGameFinished(
                room,
                "GAME_FINISHED",
                winnerPlayer,
                winner,
                winner + " won on time.",
                persisted);
    }

    private void handleResignation(GameRoom room, WebSocketSession session, int playerNumber) {
        int winnerPlayer = playerNumber == 1 ? 2 : 1;
        Long winnerUserId;
        synchronized (room) {
            if (room.getStatus() != GameRoom.Status.ACTIVE
                    || room.getPlayerNumber(session) != playerNumber) {
                return;
            }
            int resigningColor = playerNumber == 1
                    ? GameLogic.RED_PLAYER : GameLogic.BLACK_PLAYER;
            room.getGameLogic().resign(resigningColor);
            room.finish();
            winnerUserId = room.getUserId(winnerPlayer);
        }

        String gameId = room.getGameId();
        sessionManager.stopGameTimer(gameId);
        String resigningPlayer = room.getUsername(playerNumber);
        broadcast(gameId, "GAME_COMPLETING", winnerPlayer,
                resigningPlayer, "Player resigned. Saving the result...");
        boolean persisted = winnerUserId != null
                && GameDAO.completeGame(room.getDatabaseGameId(), winnerUserId);
        sendGameFinished(room, "GAME_RESIGNED", winnerPlayer, room.getUsername(winnerPlayer),
                resigningPlayer + " resigned.", persisted);
    }

    private void sendTimerUpdate(GameRoom room) {
        int activePlayer = room.getGameLogic().getCurrentPlayer()
                == GameLogic.RED_PLAYER ? 1 : 2;
        Map<String, Object> timer = new HashMap<>();
        timer.put("gameSecondsRemaining", room.getGameSecondsRemaining());
        timer.put("moveSecondsRemaining", room.getMoveSecondsRemaining());
        timer.put("activePlayer", activePlayer);
        try {
            broadcast(room.getGameId(), "TIMER", activePlayer, null,
                    objectMapper.writeValueAsString(timer));
        } catch (Exception exception) {
            System.err.println("Could not encode timer update for "
                    + room.getGameId() + ": " + exception.getMessage());
        }
    }

    private void sendGameFinished(
            GameRoom room,
            String type,
            int winnerPlayer,
            String username,
            String message,
            boolean persisted) {
        WebSocketMessage finished = new WebSocketMessage(
                type,
                room.getGameId(),
                winnerPlayer,
                room.getPlayerCount(),
                room.getStatus().name(),
                username,
                message,
                room.getDatabaseGameId(),
                persisted);
        try {
            sessionManager.sendToGame(
                    room.getGameId(),
                    objectMapper.writeValueAsString(finished));
        } catch (Exception exception) {
            System.err.println("Could not send game completion for "
                    + room.getGameId() + ": " + exception.getMessage());
        }
    }

   
    
    @Override
    // Handles the event when a text message is received from a WebSocket session
    // Retrieves the game ID from the session attributes
    // Returns if the game ID is missing
    // Retrieves the game room from the session manager
    // Returns if the game room does not exist
    // Logs the received message
    // Broadcasts the message to all players in the game room
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage textMessage) throws Exception {

        String gameId = getGameId(session);
        GameRoom room = sessionManager.getRoom(gameId);

        if (room == null) {
            sendMessage(session, new WebSocketMessage(
                    "ERROR", gameId, 0, 0, "ERROR",
                    null, "Game room not found."
            ));
            return;
        }

        String username = (String) session.getAttributes().get("username");

        int playerNumber;
        if (username != null
                && username.equals(room.getPlayer1Username())) {
            playerNumber = 1;
        } else if (username != null
                && username.equals(room.getPlayer2Username())) {
            playerNumber = 2;
        } else {
            sendMessage(session, new WebSocketMessage(
                    "ERROR", gameId, 0, room.getPlayerCount(),
                    room.getStatus().name(), username,
                    "You are not a player in this room."
            ));
            return;
        }

        if (room.getStatus() != GameRoom.Status.ACTIVE
        || !room.isPlayerConnected(1)
        || !room.isPlayerConnected(2)) {

            sendMessage(session, new WebSocketMessage(
                    "ERROR", gameId, playerNumber,
                    room.getPlayerCount(), room.getStatus().name(),
                    username, "The game is paused while a player is disconnected."
            ));

            return;
        }

        JsonNode incoming = objectMapper.readTree(
                textMessage.getPayload()
        );

        String type = incoming.hasNonNull("type")
                ? incoming.get("type").asText()
                : "";

        if ("RESIGN".equals(type) && "INTERNATIONAL".equals(room.getVariantId())) {
            handleResignation(room, session, playerNumber);
            return;
        }

        if (!"MOVE".equals(type)) {
            sendMessage(session, new WebSocketMessage(
                    "ERROR", gameId, playerNumber,
                    room.getPlayerCount(), room.getStatus().name(),
                    username, "Unsupported message type: " + type
            ));
            return;
        }

        if (room.getStatus() != GameRoom.Status.ACTIVE) {
            sendMessage(session, new WebSocketMessage(
                    "ERROR", gameId, playerNumber,
                    room.getPlayerCount(), room.getStatus().name(),
                    username, "The game has not started."
            ));
            return;
        }

        JsonNode move = incoming.get("message");

        if (move == null || !move.isObject()) {
            sendMessage(session, new WebSocketMessage(
                    "ERROR", gameId, playerNumber,
                    room.getPlayerCount(), room.getStatus().name(),
                    username, "Invalid move payload."
            ));
            return;
        }

        
        JsonNode fromRowNode = move.get("fromRow");
        JsonNode fromColNode = move.get("fromCol");
        JsonNode toRowNode = move.get("toRow");
        JsonNode toColNode = move.get("toCol");

        if (fromRowNode == null || !fromRowNode.canConvertToInt()
                || fromColNode == null || !fromColNode.canConvertToInt()
                || toRowNode == null || !toRowNode.canConvertToInt()
                || toColNode == null || !toColNode.canConvertToInt()) {
            sendMessage(session, new WebSocketMessage(
                    "ERROR", gameId, playerNumber,
                    room.getPlayerCount(), room.getStatus().name(),
                    username, "Move coordinates are missing or invalid."
            ));
            return;
        }

        int fromRow = fromRowNode.asInt();
        int fromCol = fromColNode.asInt();
        int toRow = toRowNode.asInt();
        int toCol = toColNode.asInt();

        synchronized (room) {

            if (room.getStatus() != GameRoom.Status.ACTIVE
                    || !room.isPlayerConnected(1)
                    || !room.isPlayerConnected(2)) {

                sendMessage(session, new WebSocketMessage(
                        "ERROR", gameId, playerNumber,
                        room.getPlayerCount(), room.getStatus().name(),
                        username, "The game is paused."
                ));
                return;
            }

            if (room.getPlayerNumber(session) != playerNumber) {
                sendMessage(session, new WebSocketMessage(
                        "ERROR", gameId, playerNumber,
                        room.getPlayerCount(), room.getStatus().name(),
                        username, "This connection is no longer a player."
                ));
                return;
            }

            GameLogic currentGame = room.getGameLogic();
                        Board currentBoard = currentGame.getBoard();
                        int start = currentBoard.indexAt(fromRow, fromCol);
                        int end = currentBoard.indexAt(toRow, toCol);

                        if (start < 0 || end < 0) {
                                sendMessage(session, new WebSocketMessage(
                                                "ERROR", gameId, playerNumber,
                                                room.getPlayerCount(), room.getStatus().name(),
                                                username, "Move uses an invalid or unplayable square."
                                ));
                                return;
                        }

            int expectedPlayer = currentGame.getCurrentPlayer()
                    == GameLogic.RED_PLAYER ? 1 : 2;

            if (playerNumber != expectedPlayer) {
                sendMessage(session, new WebSocketMessage(
                        "ERROR", gameId, playerNumber,
                        room.getPlayerCount(), room.getStatus().name(),
                        username, "It is not your turn."
                ));
                return;
            }

            Object sessionUserId = session.getAttributes().get("userId");

            if (!(sessionUserId instanceof Number)
                    || ((Number) sessionUserId).longValue() <= 0) {

                sendMessage(session, new WebSocketMessage(
                        "ERROR", gameId, playerNumber,
                        room.getPlayerCount(), room.getStatus().name(),
                        username, "Please log in again before moving."
                ));
                return;
            }

            long playerId = ((Number) sessionUserId).longValue();

            // Test the move without changing the live game.
            GameLogic temporaryGame = currentGame.copy();

            MoveStep acceptedMove = temporaryGame.applyMoveStep(start, end);
            if (acceptedMove == null) {
                sendMessage(session, new WebSocketMessage(
                        "ERROR", gameId, playerNumber,
                        room.getPlayerCount(), room.getStatus().name(),
                        username, "Illegal move. The move was rejected."
                ));
                return;
            }

            boolean capture = acceptedMove.isCapture();
            boolean wasKing = currentGame.getBoard()
                    .getPiece(start).isKing();
            boolean king = temporaryGame.getBoard()
                    .getPiece(end).isKing();
            boolean promoted = !wasKing && king;

            int boardSize = currentBoard.getBoardSize();
            String fromSquare = ""
                    + (char) ('a' + fromCol)
                    + (boardSize - fromRow);

            String toSquare = ""
                    + (char) ('a' + toCol)
                    + (boardSize - toRow);

            List<String> capturedSquares = new ArrayList<>();

            if (capture) {
                int capturedIndex = acceptedMove.capturedIndex();

                capturedSquares.add(
                        "" + (char) ('a' + currentBoard.colOf(capturedIndex))
                                + (boardSize
                                        - currentBoard.rowOf(capturedIndex))
                );
            }

            List<String> soundCues = new ArrayList<>();
            List<String> animationCues = new ArrayList<>();

            soundCues.add(capture ? "CAPTURE" : "MOVE");
            animationCues.add(capture ? "JUMP" : "SLIDE");

            if (promoted) {
                soundCues.add("PROMOTION");
                animationCues.add("CROWN");
            }

                System.out.println("========== GAME STATE CHECK ==========");
                System.out.println("Game ID: " + room.getDatabaseGameId());
                System.out.println("Is Game Over: " + temporaryGame.isGameOver());
                System.out.println("Game State: " + temporaryGame.getGameState());
                System.out.println("Current Player: " + temporaryGame.getCurrentPlayer());
                System.out.println("======================================");

            if (temporaryGame.isGameOver()) {
                boolean draw = temporaryGame.getGameState()
                        == GameLogic.GameState.DRAW;

                soundCues.add(draw ? "DRAW" : "VICTORY");
                animationCues.add(draw ? "DRAW" : "CELEBRATE");
                broadcast(gameId, "GAME_COMPLETING", playerNumber, username,
                        "Saving the completed game...");
            }

            int moveNumber = room.getSavedMoveCount() + 1;

            Map<String, Object> moveData = new HashMap<>();

            moveData.put("version", 1);
            moveData.put("moveNumber", moveNumber);

            moveData.put("start", start);
            moveData.put("end", end);

            moveData.put("fromRow", fromRow);
            moveData.put("fromCol", fromCol);
            moveData.put("toRow", toRow);
            moveData.put("toCol", toCol);

            moveData.put("from", fromSquare);
            moveData.put("to", toSquare);
            moveData.put(
                    "notation",
                    fromSquare + (capture ? "x" : "-") + toSquare
            );

            moveData.put("capture", capture);
            moveData.put("captured", capturedSquares);
            moveData.put("wasKing", wasKing);
            moveData.put("king", king);
            moveData.put("promoted", promoted);

            moveData.put("player", currentGame.getCurrentPlayer());
            moveData.put("nextPlayer", temporaryGame.getCurrentPlayer());
            moveData.put(
                    "forcedJumpIndex",
                    temporaryGame.getForcedJumpIndex()
            );
            moveData.put(
                    "turnComplete",
                    !temporaryGame.isMultiJumpInProgress()
            );
            moveData.put(
                    "gameState",
                    temporaryGame.getGameState().name()
            );

            moveData.put("soundCues", soundCues);
            moveData.put("animationCues", animationCues);
            moveData.put(
                    "animationDurationMs",
                    capture || promoted ? 350 : 200
            );

            String savedMoveMessage =
                    objectMapper.writeValueAsString(moveData);

            // Save before changing the live game.
            boolean saved = MoveDAO.saveMove(
                    room.getDatabaseGameId(),
                    playerId,
                    moveNumber,
                    moveData
            );

            if (!saved) {
                sendMessage(session, new WebSocketMessage(
                        "ERROR", gameId, playerNumber,
                        room.getPlayerCount(), room.getStatus().name(),
                        username,
                        "The move could not be confirmed as saved. "
                                + "The live board has not changed."
                ));
                if (temporaryGame.isGameOver()) {
                    broadcast(gameId, "GAME_SAVE_FAILED", playerNumber,
                                    username, "The completed game could not be saved.");
                }
                return;
            }

            room.commitSavedMove(temporaryGame);
            if (!temporaryGame.isMultiJumpInProgress()) {
                room.resetMoveTimer();
            }

            boolean persisted = true;
            if (temporaryGame.isGameOver()) {
                boolean draw = temporaryGame.getGameState() == GameLogic.GameState.DRAW;
                Long winnerUserId = draw ? null : playerId;
                room.finish();
                sessionManager.stopGameTimer(gameId);
                persisted = GameDAO.completeGame(
                                room.getDatabaseGameId(), winnerUserId);
                if (!persisted) {
                    System.err.println("CRITICAL: game " + gameId + " ended in memory but database completion failed.");
                }
            }

            broadcast(
                    gameId,
                    "MOVE",
                    playerNumber,
                    username,
                    savedMoveMessage
            );
            if (temporaryGame.isGameOver()) {
                boolean draw = temporaryGame.getGameState()
                        == GameLogic.GameState.DRAW;
                sendGameFinished(
                        room,
                        "GAME_FINISHED",
                        playerNumber,
                        username,
                        draw ? "Game ended in a draw."
                                : username + " won the game.",
                        persisted);
            } else {
                sendTimerUpdate(room);
            }
        }

    }



   @Override
    // Handles the event when a WebSocket connection is closed
    // Retrieves the game ID from the session attributes
    // Returns if the game ID is missing
    // Retrieves the game room from the session manager
    // Returns if the game room does not exist
   
public void afterConnectionClosed(
        WebSocketSession session,
        CloseStatus status) {

        String gameId = getGameId(session);

        if (gameId == null) {
            sessionManager.removeSession(session);
            return;
        }

        GameRoom room = sessionManager.getRoom(gameId);

        if (room == null) {
            sessionManager.removeSession(session);
            return;
        }

        int playerNumber = getPlayerNumber(room, session);

        
        if (playerNumber == 0) {
            sessionManager.removeSession(session);
            return;
        }

        String username =
        playerNumber == 1
                ? room.getPlayer1Username()
                : room.getPlayer2Username();

        sessionManager.removePlayerFromGame(gameId, session);
        sessionManager.removeSession(session);

        GameRoom updatedRoom = sessionManager.getRoom(gameId);

        if (updatedRoom != null
                && updatedRoom.getStatus() != GameRoom.Status.FINISHED) {

            broadcast(
                    gameId,
                    "PLAYER_DISCONNECTED",
                    playerNumber,
                    username,
                    username + " disconnected. Waiting for reconnection."
            );

            broadcast(
                    gameId,
                    "GAME_WAITING",
                    null,
                    null,
                    "A player disconnected. The match is temporarily paused."
            );
        }

            
    }

    //simple getters for broadcast message system
    private int getPlayerNumber(
            GameRoom room,
            WebSocketSession session) {

        if (room == null) {
            return 0;
        }

        if (room.getPlayer1() != null &&
                room.getPlayer1().getId().equals(session.getId())) {
            return 1;
        }

        if (room.getPlayer2() != null &&
                room.getPlayer2().getId().equals(session.getId())) {
            return 2;
        }

        return 0;
    }

    // Retrieves the game ID from the WebSocket session's URI query parameters
    private String getGameId(WebSocketSession session) {

        if (session.getUri() == null) {
            return null;
        }

        String query = session.getUri().getQuery();

        if (query == null) {
            return null;
        }

        for (String parameter : query.split("&")) {

            String[] parts = parameter.split("=");

            if (parts.length == 2 &&
                    parts[0].equals("gameId")) {

                return parts[1];
            }
        }

        return null;
    }
}