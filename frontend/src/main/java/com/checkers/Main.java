package com.checkers;

import com.checkers.controller.GameBoardController;
import com.checkers.controller.GameModeSelectionController;
import com.checkers.controller.LocalGameOptions;
import com.checkers.api.AuthApi;
import com.checkers.controller.LoginController;
import com.checkers.controller.MainMenuController;
import com.checkers.controller.RegisterController;
import com.checkers.controller.ReinforcementLearningTrainer;
import com.checkers.api.GameApi;
import com.checkers.controller.GameLobbyController;
import com.checkers.controller.VariantSelectionController;
import com.checkers.logic.GameLogic;
import com.checkers.variants.GameFactory;
import com.checkers.variants.VariantRegistry;
import com.checkers.controller.ReplayController;
import com.checkers.controller.Settings;
import com.checkers.localization.AppText;
import com.checkers.session.RememberedLoginStore;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class Main extends Application {

    private static Stage stage;
    private static String selectedWindowSize = "Medium";
    private static String loginUsername;
    private static String loginPassword;

    private static final AuthApi authApi = new AuthApi();

    private static final GameApi gameApi = new GameApi(authApi);

    @Override
    public void start(Stage primaryStage) {

        stage = primaryStage;

        stage.setTitle("Neapolitan Checkers");
        stage.setResizable(false);

        showLogin();

        stage.show();
    }

    public static void showGameBoard() {

        GameBoardController controller = new GameBoardController();

        Scene scene = controller.createScene();

        stage.setScene(scene);
        applyWindowSize();
    }

    public static AuthApi getAuthApi() {
        return authApi;
    }

    public static void showLogin() {

        LoginController controller = new LoginController(authApi);

        Scene scene = controller.createScene();

        stage.setScene(scene);
        applyWindowSize();
    }

    public static void showRegister() {

        RegisterController controller = new RegisterController(authApi);

        Scene scene = controller.createScene();

        stage.setScene(scene);
        applyWindowSize();
    }

    public static void showMainMenu() {

        MainMenuController controller = new MainMenuController(authApi);

        Scene scene = controller.createScene();

        stage.setScene(scene);
        applyWindowSize();
    }

    public static void showGameLobby() {

        GameLobbyController controller = new GameLobbyController();

        Scene scene = controller.createScene();

        stage.setScene(scene);
        applyWindowSize();
    }

    public static void showOnlineGameBoard(GameBoardController controller) {
        Scene scene = controller.createScene();
        stage.setScene(scene);
        applyWindowSize();
    }

    public static void showVariantSelection() {
        VariantSelectionController controller = new VariantSelectionController(stage);
        controller.show();
        applyWindowSize();
    }

    public static void showAiTraining() {
        new ReinforcementLearningTrainer(stage).show();
        applyWindowSize();
    }

    public static void showGameModeSelection(String variantId) {
        new GameModeSelectionController(stage, variantId).show();
        applyWindowSize();
    }

    public static void showGameBoard(String variantId) {
        showGameBoard(variantId, LocalGameOptions.human());
    }

    public static void showGameBoard(String variantId, LocalGameOptions options) {
        GameFactory factory = new GameFactory(VariantRegistry.defaults());

        GameLogic game = factory.createGame(variantId);
        ReinforcementLearningTrainer.TrainedAgent agent;
        try {
            agent = options.opponent() == LocalGameOptions.Opponent.AI
                    ? ReinforcementLearningTrainer.loadOrInitialize(
                            game.getRules(), options.difficulty())
                    : null;
        } catch (java.io.IOException exception) {
            new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR,
                    "Could not load the trained model: " + exception.getMessage()).show();
            return;
        }

        GameBoardController controller = new GameBoardController(game, agent);
        controller.configureLocalPersistence(gameApi, options);

        stage.setScene(controller.createScene());
        stage.setTitle("Neapolitan Checkers - " + variantId);
        applyWindowSize();
        stage.show();
    }

    // Opens the screen that lists the player's completed games.
    public static void showReplays() {
        ReplayController controller = new ReplayController(gameApi);

        Scene scene = controller.createScene();

        stage.setScene(scene);
        stage.setTitle("Neapolitan Checkers - Replays");
        applyWindowSize();
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }


    // opens settings screen for the current game
    public static void showSettings(GameBoardController controller) {

        controller.pauseLocalTimer();
        Settings settings = new Settings();

        Scene scene = settings.createScene(
                () -> showGameBoard(controller),
                () -> showMainMenu(),
                () -> showSettings(controller)
        );

        stage.setScene(scene);
        stage.setTitle(AppText.text("Neapolitan Checkers - Pause Menu"));
        applyWindowSize();
    }

    // returns to existing game without resetting its logic
    public static void showGameBoard(GameBoardController controller) {

        stage.setScene(controller.createScene());
        stage.setTitle("Neapolitan Checkers");
        applyWindowSize();
    }

    // changes application window size
    public static void setWindowSize(String size) {

        selectedWindowSize = size;
        applyWindowSize();
    }

    private static void applyWindowSize() {
        if (stage == null) {
            return;
        }

        stage.setFullScreen(false);
        stage.setResizable(false);

        switch (selectedWindowSize) {
            case "Small" -> {
                stage.setWidth(540);
                stage.setHeight(700);
            }

            case "Medium" -> {
                stage.setWidth(700);
                stage.setHeight(900);
            }

            case "Large" -> {
                stage.setWidth(1000);
                stage.setHeight(900);
            }

            case "Full Screen" -> {
                stage.setFullScreen(true);
            }

            default -> {
                selectedWindowSize = "Medium";
                stage.setWidth(700);
                stage.setHeight(900);
            }
        }
    }

    public static void rememberLoginForQuit(String username, String password) {
        loginUsername = username;
        loginPassword = password;
    }

    public static boolean clearRememberedLogin() {
        try {
            RememberedLoginStore.clear();
            loginUsername = null;
            loginPassword = null;
            return true;
        } catch (IllegalStateException | SecurityException exception) {
            new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR,
                    "Could not clear remembered login information: "
                            + exception.getMessage()).show();
            return false;
        }
    }

    public static void quitAndRememberLogin() {
        try {
            if (loginUsername != null && loginPassword != null) {
                RememberedLoginStore.save(loginUsername, loginPassword);
            }
        } catch (IllegalStateException | SecurityException exception) {
            new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.ERROR,
                    "Could not save remembered login information: "
                            + exception.getMessage()).show();
            return;
        }
        javafx.application.Platform.exit();
    }

}