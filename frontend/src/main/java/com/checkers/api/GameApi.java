package com.checkers.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class GameApi {

        //sends info to our gamecontroller to create/join/get games

    private static final String BASE_URL =
        "https://neapolitancheckers.onrender.com/api/games";

    private final HttpClient client;
    private final ObjectMapper mapper;

    public GameApi(AuthApi authApi) {
        this.client = authApi.getClient();
        this.mapper = new ObjectMapper();
    }

    public JsonNode createGame(String visibility, String variantId)
        throws Exception {

        String url = BASE_URL
                + "?visibility=" + visibility
                + "&variantId=" + canonicalVariantId(variantId);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .POST(HttpRequest.BodyPublishers.noBody())
                .header("Accept", "application/json")
                .build();

        return send(request);
    }

    public JsonNode getOpenGames()
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/open"))
                .GET()
                .header("Accept", "application/json")
                .build();

        return send(request);
    }

    public void warmUp() throws Exception {
        getOpenGames();
    }

    public JsonNode joinPublicGame(String gameId)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        BASE_URL + "/" + gameId + "/join"
                ))
                .POST(HttpRequest.BodyPublishers.noBody())
                .header("Accept", "application/json")
                .build();

        return send(request);
    }

    public JsonNode joinPrivateGame(String joinCode)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        BASE_URL + "/join/" + joinCode
                ))
                .POST(HttpRequest.BodyPublishers.noBody())
                .header("Accept", "application/json")
                .build();

        return send(request);
    }

    public JsonNode getGame(String gameId)
            throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        BASE_URL + "/" + gameId
                ))
                .GET()
                .header("Accept", "application/json")
                .build();

        return send(request);
    }

    public JsonNode getCompletedGamesForPlayer(long playerId)
            throws Exception {
        if (playerId <= 0) {
            throw new IllegalArgumentException("Invalid player ID.");
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/player/" + playerId + "/history"))
                .timeout(java.time.Duration.ofSeconds(20))
                .GET()
                .header("Accept", "application/json")
                .build();
        return send(request);
    }

    public JsonNode saveCompletedLocalGame(
            String variantId,
            String opponent,
            String result,
            Integer winnerPlayer,
            List<Map<String, Object>> moves,
            boolean timedOut) throws Exception {
        return saveCompletedLocalGame(variantId, opponent, result, winnerPlayer,
                moves, timedOut ? "TIMEOUT" : "RULES");
    }

    public JsonNode saveCompletedLocalGame(
            String variantId,
            String opponent,
            String result,
            Integer winnerPlayer,
            List<Map<String, Object>> moves,
            String reason) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("variantId", canonicalVariantId(variantId));
        body.put("opponent", opponent);
        body.put("result", result);
        body.put("winnerPlayer", winnerPlayer);
        body.put("moves", moves);
        body.put("reason", reason);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/local/complete"))
                .timeout(java.time.Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
        return send(request);
    }

    // Retrieves all saved moves for a game.
    public JsonNode getReplay(long databaseGameId)
            throws Exception {

        if (databaseGameId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid database game ID."
            );
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        BASE_URL + "/" + databaseGameId + "/replay"
                ))
                .GET()
                .header("Accept", "application/json")
                .build();

        return send(request);
    }

    // Retrieves the board after a selected number of moves.
    public JsonNode getReplayPosition(
            long databaseGameId,
            int position) throws Exception {

        if (databaseGameId <= 0 || position < 0) {
            throw new IllegalArgumentException(
                    "Invalid game ID or replay position."
            );
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        BASE_URL + "/" + databaseGameId
                                + "/replay?position=" + position
                ))
                .GET()
                .header("Accept", "application/json")
                .build();

        return send(request);
    }
    private JsonNode send(HttpRequest request)
            throws Exception {

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        JsonNode body = mapper.readTree(response.body());

        if (response.statusCode() < 200
                || response.statusCode() >= 300) {

                System.err.println("========== API REQUEST FAILED ==========");
                System.err.println("URL: " + request.uri());
                System.err.println("HTTP Status: " + response.statusCode());
                System.err.println("Response Body: " + response.body());

                throw new Exception(
                        "HTTP " + response.statusCode() + ": " + response.body()
                );
        }

        return body;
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
}