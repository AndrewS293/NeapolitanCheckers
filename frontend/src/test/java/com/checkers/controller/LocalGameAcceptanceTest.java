package com.checkers.controller;

import com.checkers.api.AuthApi;
import com.checkers.api.GameApi;
import com.checkers.logic.GameLogic;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.checkers.logic.Move.TurnMove;
import com.checkers.variants.GameFactory;
import com.checkers.variants.VariantRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LocalGameAcceptanceTest {

    private final VariantRegistry variants = VariantRegistry.defaults();

    //AC 1.1, 1.2, 1.3
    @Test
    void newGameOffersHumanAndAiOpponentSelections() {
        assertEquals(List.of(LocalGameOptions.Opponent.HUMAN,
                        LocalGameOptions.Opponent.AI),
                List.of(LocalGameOptions.Opponent.values()));
        assertEquals(LocalGameOptions.Opponent.HUMAN,
                LocalGameOptions.human().opponent());
        assertNull(LocalGameOptions.human().difficulty());
    }

    //AC 2.1
    @Test
    void aiSelectionRequiresAndKeepsChosenDifficulty() {
        LocalGameOptions options = LocalGameOptions.ai(
                ReinforcementLearningTrainer.Difficulty.MEDIUM);

        assertEquals(LocalGameOptions.Opponent.AI, options.opponent());
        assertEquals(ReinforcementLearningTrainer.Difficulty.MEDIUM,
                options.difficulty());
        assertThrows(NullPointerException.class,
                () -> LocalGameOptions.ai(null));
    }

    //AC 2.2, 2.3
    @Test
    void hardSearchesDeeperAndEasyMakesMoreWeakeningMoves() {
        var easy = ReinforcementLearningTrainer.Difficulty.EASY;
        var medium = ReinforcementLearningTrainer.Difficulty.MEDIUM;
        var hard = ReinforcementLearningTrainer.Difficulty.HARD;

        assertTrue(hard.searchDepth() > medium.searchDepth());
        assertTrue(medium.searchDepth() > easy.searchDepth());
        assertTrue(easy.randomMoveChance() > medium.randomMoveChance());
        assertTrue(medium.randomMoveChance() > hard.randomMoveChance());
    }


    //AC 3.1, 3.2
    @Test
    void aiRunsOnlyOnItsConfiguredTurnAndNeverInHumanMode() {
        GameLogic game = new GameFactory(variants).createGame("SENEGALESE");
        var agent = agentFor("SENEGALESE", 10,
                ReinforcementLearningTrainer.Difficulty.EASY);

        assertFalse(ReinforcementLearningTrainer.shouldPlayAsAi(
                game, agent, false, false));
        assertFalse(ReinforcementLearningTrainer.shouldPlayAsAi(
                game, null, false, false));

        TurnMove humanMove = game.getRules().getLegalTurns(
                game.getBoard(), game.getCurrentPlayer()).getFirst();
        play(game, humanMove);

        assertTrue(ReinforcementLearningTrainer.shouldPlayAsAi(
                game, agent, false, false));
        assertFalse(ReinforcementLearningTrainer.shouldPlayAsAi(
                game, agent, false, true));
        assertFalse(ReinforcementLearningTrainer.shouldPlayAsAi(
                game, agent, true, false));
    }

    //AC 4.1
    @Test
    void aiChoosesACompleteLegalMoveForSenegaleseAndOtherRegisteredVariants() {
        for (String variantId : List.of("AMERICAN", "MALAYSIAN", "THAI", "SENEGALESE", "INTERNATIONAL")) {
            GameLogic game = new GameFactory(variants).createGame(variantId);
            var agent = agentFor(variantId, game.getConfig().getBoardSize(),
                    ReinforcementLearningTrainer.Difficulty.HARD);
            play(game, game.getRules().getLegalTurns(
                    game.getBoard(), game.getCurrentPlayer()).getFirst());

            TurnMove selected = ReinforcementLearningTrainer.selectMove(agent, game);

            assertNotNull(selected, variantId);
            assertTrue(game.getRules().getLegalTurns(
                            game.getBoard(), game.getCurrentPlayer()).contains(selected),
                    variantId + " AI must choose a variant-legal turn");
            play(game, selected);
            assertEquals(GameLogic.RED_PLAYER, game.getCurrentPlayer(), variantId);
        }
    }

    @Test
    void internationalVariantIsAvailableInLocalSelector() {
        assertTrue(VariantSelectionController.variantCardIds().contains("INTERNATIONAL"));
        assertTrue(new GameFactory(variants).getAvailableVariants().stream()
                .anyMatch(variant -> variant.id().equals("INTERNATIONAL")));
    }

        @Test
        void senegaleseIsRegisteredAndStartsWithItsExpectedBoard() {
                GameFactory factory = new GameFactory(variants);
                GameLogic game = factory.createGame("SENEGALESE");

                assertEquals(10, game.getBoard().getBoardSize());
                assertEquals(20, game.countPieces(GameLogic.RED_PLAYER));
                assertEquals(20, game.countPieces(GameLogic.BLACK_PLAYER));
                assertTrue(variants.getAll().stream()
                                .anyMatch(rules -> rules.getVariantId().equals("SENEGALESE")));
                assertTrue(factory.getAvailableVariants().stream()
                        .anyMatch(variant -> variant.id().equals("SENEGALESE")));
                assertTrue(VariantSelectionController.variantCardIds().contains("SENEGALESE"));
                assertEquals(6, VariantSelectionController.variantCardIds().size());

                TurnMove opening = game.getRules().getLegalTurns(
                        game.getBoard(), GameLogic.RED_PLAYER).getFirst();
                for (var step : opening.steps()) {
                    assertTrue(game.move(step.startIndex(), step.endIndex()));
                }
                assertEquals(GameLogic.BLACK_PLAYER, game.getCurrentPlayer());
        }

        @Test
        void malaysianIsRegisteredAndStartsWithItsExpectedBoard() {
                GameFactory factory = new GameFactory(variants);
                GameLogic game = factory.createGame("MALAYSIAN");

                assertEquals(12, game.getBoard().getBoardSize());
                assertEquals(30, game.countPieces(GameLogic.RED_PLAYER));
                assertEquals(30, game.countPieces(GameLogic.BLACK_PLAYER));
                assertTrue(variants.getAll().stream()
                                .anyMatch(rules -> rules.getVariantId().equals("MALAYSIAN")));
                assertTrue(factory.getAvailableVariants().stream()
                        .anyMatch(variant -> variant.id().equals("MALAYSIAN")));
                assertTrue(VariantSelectionController.variantCardIds().contains("MALAYSIAN"));
                assertEquals(6, VariantSelectionController.variantCardIds().size());

                TurnMove opening = game.getRules().getLegalTurns(
                        game.getBoard(), GameLogic.RED_PLAYER).getFirst();
                for (var step : opening.steps()) {
                    assertTrue(game.move(step.startIndex(), step.endIndex()));
                }
                assertEquals(GameLogic.BLACK_PLAYER, game.getCurrentPlayer());
        }


        @Test
        void thaiIsRegisteredAndStartsWithItsExpectedBoard() {
                GameFactory factory = new GameFactory(variants);
                GameLogic game = factory.createGame("THAI");

                assertEquals(8, game.getBoard().getBoardSize());
                assertEquals(8, game.countPieces(GameLogic.RED_PLAYER));
                assertEquals(8, game.countPieces(GameLogic.BLACK_PLAYER));
                assertTrue(variants.getAll().stream()
                                .anyMatch(rules -> rules.getVariantId().equals("THAI")));
                assertTrue(factory.getAvailableVariants().stream()
                        .anyMatch(variant -> variant.id().equals("THAI")));
                assertTrue(VariantSelectionController.variantCardIds().contains("THAI"));
                assertEquals(6, VariantSelectionController.variantCardIds().size());

                TurnMove opening = game.getRules().getLegalTurns(
                        game.getBoard(), GameLogic.RED_PLAYER).getFirst();
                for (var step : opening.steps()) {
                    assertTrue(game.move(step.startIndex(), step.endIndex()));
                }
                assertEquals(GameLogic.BLACK_PLAYER, game.getCurrentPlayer());
        }


    @Test
    void internationalAiCanRespondUsingTheSameLoaderAsTheGameScreen() throws Exception {
        GameLogic game = new GameFactory(variants).createGame("INTERNATIONAL");
        var agent = ReinforcementLearningTrainer.loadOrInitialize(
                game.getRules(), ReinforcementLearningTrainer.Difficulty.EASY);

        play(game, game.getRules().getLegalTurns(
                game.getBoard(), game.getCurrentPlayer()).getFirst());
        assertTrue(ReinforcementLearningTrainer.shouldPlayAsAi(game, agent, false, false));

        TurnMove response = ReinforcementLearningTrainer.selectMove(agent, game);
        assertNotNull(response);
        play(game, response);
        assertEquals(GameLogic.RED_PLAYER, game.getCurrentPlayer());
    }

    @Test
    void completedInternationalGameCanBeReadBackFromDeviceStorage(@TempDir Path directory)
            throws Exception {
        GameLogic game = new GameFactory(variants).createGame("INTERNATIONAL");
        var opening = LocalReplayStore.frame(game);
        play(game, game.getRules().getLegalTurns(
                game.getBoard(), game.getCurrentPlayer()).getFirst());
        game.resign(GameLogic.BLACK_PLAYER);
        var completed = LocalReplayStore.frame(game);
        LocalReplayStore.save(directory, "International Checkers", "AI", "WIN",
                List.of(opening, completed), "RESIGNATION");

        var games = LocalReplayStore.load(directory);
        assertEquals(1, games.size());
        var positions = games.getFirst().path("positions");
        assertEquals(2, positions.size());
        assertEquals("INTERNATIONAL", positions.get(0).path("variantId").asText());
        assertEquals(100, positions.get(0).path("board").size());
        assertEquals("IN_PROGRESS", positions.get(0).path("gameState").asText());
        assertEquals("RED_WON", positions.get(1).path("gameState").asText());
        assertEquals(1, positions.get(1).path("moveCount").asInt());
    }

    @Test
    void uploadsLegacyInternationalReplayAndRemembersDatabaseId(@TempDir Path directory)
            throws Exception {
        GameLogic game = new GameFactory(variants).createGame("INTERNATIONAL");
        var opening = LocalReplayStore.frame(game);
        TurnMove move = game.getRules().getLegalTurns(
                game.getBoard(), game.getCurrentPlayer()).getFirst();
        play(game, move);
        game.resign(GameLogic.RED_PLAYER);
        LocalReplayStore.save(directory, "International Checkers", "AI", "LOSS",
                List.of(opening, LocalReplayStore.frame(game)), "RESIGNATION");

        String file = LocalReplayStore.load(directory).getFirst().path("localFile").asText();
        ObjectMapper mapper = new ObjectMapper();
        var legacy = (com.fasterxml.jackson.databind.node.ObjectNode)
                mapper.readTree(directory.resolve(file).toFile());
        legacy.remove("reason");
        mapper.writeValue(directory.resolve(file).toFile(), legacy);
        AtomicInteger uploads = new AtomicInteger();
        GameApi api = new GameApi(new AuthApi()) {
            @Override
            public JsonNode saveCompletedLocalGame(String variantId, String opponent, String result,
                    Integer winnerPlayer, List<Map<String, Object>> moves, String reason) {
                uploads.incrementAndGet();
                assertEquals("INTERNATIONAL", variantId);
                assertEquals("AI", opponent);
                assertEquals("BLACK_WON", result);
                assertEquals(2, winnerPlayer);
                assertEquals("RESIGNATION", reason);
                assertEquals(List.of(Map.of("start", move.steps().getFirst().startIndex(),
                        "end", move.steps().getFirst().endIndex(), "player", GameLogic.RED_PLAYER,
                        "gameState", "BLACK_WON")), moves);
                return mapper.createObjectNode().put("databaseGameId", 42);
            }
        };

        assertEquals(42, LocalReplayStore.upload(directory, file, api));
        assertEquals(42, LocalReplayStore.load(directory).getFirst().path("databaseGameId").asLong());
        assertEquals(42, LocalReplayStore.upload(directory, file, api));
        assertEquals(1, uploads.get());
    }

    private ReinforcementLearningTrainer.TrainedAgent agentFor(
            String variantId, int boardSize,
            ReinforcementLearningTrainer.Difficulty difficulty) {
        return new ReinforcementLearningTrainer.TrainedAgent(
                variantId, boardSize, difficulty,
                new double[] { 0, 1.1, 1.35, 0.16, 0.12, 0.08 });
    }

    private void play(GameLogic game, TurnMove turn) {
        for (var step : turn.steps()) {
            assertTrue(game.move(step.startIndex(), step.endIndex()));
        }
    }
}