package com.checkers.controller;

import com.checkers.api.GameApi;
import com.checkers.logic.GameLogic;
import com.checkers.logic.Piece;
import com.checkers.variants.GameFactory;
import com.checkers.variants.VariantRegistry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;

final class LocalReplayStore {
    private static final ObjectMapper JSON = new ObjectMapper();

    private LocalReplayStore() {
    }

    static ObjectNode frame(GameLogic game) {
        ObjectNode frame = JSON.createObjectNode();
        frame.put("variantId", game.getConfig().getVariantId());
        frame.put("currentPlayer", game.getCurrentPlayer());
        frame.put("gameState", game.getGameState().name());
        var cells = frame.putArray("board");
        for (int index = 0; index < game.getBoard().getCellCount(); index++) {
            cells.add(game.getBoard().getPiece(index).getType());
        }
        return frame;
    }

    static void save(Path directory, String variant, String opponent, String outcome,
                     List<ObjectNode> frames, String reason) throws IOException {
        ObjectNode replay = JSON.createObjectNode();
        replay.put("startedAt", LocalDateTime.now().toString());
        replay.put("variant", variant);
        replay.put("opponent", opponent);
        replay.put("outcome", outcome);
        replay.put("reason", reason);
        var positions = replay.putArray("positions");
        for (int position = 0; position < frames.size(); position++) {
            ObjectNode frame = frames.get(position).deepCopy();
            frame.put("position", position);
            frame.put("moveCount", frames.size() - 1);
            positions.add(frame);
        }

        Files.createDirectories(directory);
        write(directory.resolve(UUID.randomUUID() + ".json"), replay);
    }

    private static void write(Path file, ObjectNode replay) throws IOException {
        Path directory = file.getParent();
        Path pending = Files.createTempFile(directory, "replay-", ".tmp");
        try {
            JSON.writeValue(pending.toFile(), replay);
            Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    static List<JsonNode> load(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<JsonNode> games = new ArrayList<>();
        try (var paths = Files.list(directory)) {
            for (Path file : paths.filter(path -> path.toString().endsWith(".json")).toList()) {
                try {
                    JsonNode game = JSON.readTree(file.toFile());
                    if (game != null && game.path("positions").isArray()
                            && !game.path("positions").isEmpty()) {
                        ObjectNode entry = (ObjectNode) game;
                        entry.put("localFile", file.getFileName().toString());
                        games.add(entry);
                    }
                } catch (IOException exception) {
                    System.err.println("Could not read local replay: " + exception.getMessage());
                }
            }
        }
        games.sort(Comparator.comparing((JsonNode game) -> game.path("startedAt").asText()).reversed());
        return games;
    }

    static synchronized long upload(Path directory, String localFile, GameApi api) throws Exception {
        Path file = directory.resolve(localFile);
        ObjectNode replay = (ObjectNode) JSON.readTree(file.toFile());
        long existingId = replay.path("databaseGameId").asLong();
        if (existingId > 0) {
            return existingId;
        }

        JsonNode positions = replay.path("positions");
        String variantId = canonicalVariantId(
                positions.get(0).path("variantId").asText());
        GameLogic game = new GameFactory(VariantRegistry.defaults()).createGame(variantId);
        List<Map<String, Object>> moves = reconstructMoves(game, positions);
        String result = positions.get(positions.size() - 1).path("gameState").asText();
        Integer winner = switch (result) {
            case "RED_WON" -> 1;
            case "BLACK_WON" -> 2;
            case "DRAW" -> null;
            default -> throw new IOException("This replay has no completed result.");
        };
        String reason = game.getGameState().name().equals(result)
                ? "RULES" : replay.path("reason").asText("RESIGNATION");
        if (!moves.isEmpty()) {
            moves.getLast().put("gameState", result);
        }
        long id = api.saveCompletedLocalGame(
                variantId, replay.path("opponent").asText(), result, winner, moves, reason)
                .path("databaseGameId").asLong();
        if (id <= 0) {
            throw new IOException("The server did not confirm a database game ID.");
        }
        replay.put("databaseGameId", id);
        write(file, replay);
        return id;
    }

    private static List<Map<String, Object>> reconstructMoves(GameLogic game, JsonNode positions)
            throws IOException {
        List<Map<String, Object>> moves = new ArrayList<>();
        if (!frame(game).path("board").equals(positions.get(0).path("board"))) {
            throw new IOException("The replay does not match the starting board.");
        }
        for (int position = 1; position < positions.size(); position++) {
            JsonNode next = positions.get(position).path("board");
            var board = game.getBoard();
            int player = game.getCurrentPlayer();
            GameLogic matchingGame = null;
            Map<String, Object> matchingMove = null;
            for (int start = 0; start < board.getCellCount() && matchingGame == null; start++) {
                Piece from = board.getPiece(start);
                if (from.isEmpty() || from.isRed() != (player == GameLogic.RED_PLAYER)
                        || next.path(start).asInt(-1) != Piece.empty) {
                    continue;
                }
                for (int end = 0; end < board.getCellCount(); end++) {
                    if (!board.isEmpty(end) || next.path(end).asInt() == Piece.empty
                            || !game.isValidMove(start, end)) {
                        continue;
                    }
                    GameLogic candidate = game.copy();
                    if (candidate.move(start, end) && frame(candidate).path("board").equals(next)) {
                        matchingGame = candidate;
                        matchingMove = new LinkedHashMap<>();
                        matchingMove.put("start", start);
                        matchingMove.put("end", end);
                        matchingMove.put("player", player);
                        matchingMove.put("gameState", candidate.getGameState().name());
                        break;
                    }
                }
            }
            if (matchingGame == null) {
                throw new IOException("Could not reconstruct replay move " + position + ".");
            }
            moves.add(matchingMove);
            // Apply to the original game so the caller can read the terminal state.
            game.move((int) matchingMove.get("start"), (int) matchingMove.get("end"));
        }
        return moves;
    }

    private static String canonicalVariantId(String variant) {
        if (variant == null) {
            return "";
        }

        String normalized = variant.trim()
                .replace(" ", "")
                .replace("-", "")
                .toUpperCase(java.util.Locale.ROOT);

        return switch (normalized) {
            case "AMERICANCHECKERS", "AMERICAN" -> "AMERICAN";
            case "MALAYSIANCHECKERS", "MALAYSIANDRAUGHTS", "MALAYSIAN" -> "MALAYSIAN";
            case "THAICHECKERS", "THAIDRAUGHTS", "THAI" -> "THAI";
            case "TURKISHCHECKERS", "TURKISHDRAUGHTS", "TURKISH" -> "TURKISH";
            case "SENEGALESECHECKERS", "SENEGALESEDRAUGHTS", "SENEGALESE" -> "SENEGALESE";
            case "INTERNATIONALCHECKERS", "INTERNATIONALDRAUGHTS", "INTERNATIONAL" -> "INTERNATIONAL";
            default -> variant.trim().toUpperCase(java.util.Locale.ROOT);
        };
    }

    static Path directory(long userId) {
        return Path.of(System.getProperty("user.home"), ".neapolitan-checkers",
                "replays", Long.toString(userId));
    }
}
