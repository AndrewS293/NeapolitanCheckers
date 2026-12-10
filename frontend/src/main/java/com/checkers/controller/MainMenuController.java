package com.checkers.controller;

import com.checkers.Main;
import com.checkers.api.AuthApi;
import com.checkers.localization.AppText;
import com.checkers.model.User;
import com.checkers.session.SessionManager;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class MainMenuController {

        private final AuthApi authApi;

        public MainMenuController(AuthApi authApi) {
                this.authApi = authApi;
        }

        public Scene createScene() {

                User user = SessionManager.getCurrentUser();

                Label title = new Label(AppText.text("Neapolitan Checkers"));

                title.setStyle(
                                "-fx-font-size: 28px; " +
                                                "-fx-font-weight: bold; -fx-text-fill: " + AppTheme.INK + ";");

                Label welcome = new Label(
                                AppText.text("Welcome, {0}!", user.getUsername()));

                Button playButton = new Button(AppText.text("Play Locally"));
                AppTheme.stylePrimaryButton(playButton);
                playButton.setOnAction(event -> {
                        Main.showVariantSelection();
                });

                Button playOnlineButton = new Button(AppText.text("Play Online"));
                AppTheme.stylePrimaryButton(playOnlineButton);
                playOnlineButton.setOnAction(event -> {
                        Main.showGameLobby();
                });

                // Opens the player's completed-game history and replay screen.
                Button replayButton = new Button(AppText.text("Game History and Replays"));
                AppTheme.stylePrimaryButton(replayButton);

                replayButton.setOnAction(event -> {
                        Main.showReplays();
                });

                Button logoutButton = new Button(AppText.text("Logout"));
                AppTheme.styleSecondaryButton(logoutButton);

                logoutButton.setOnAction(event -> {

                        try {
                                authApi.logout();
                        } catch (Exception ignored) {
                        }

                        if (!Main.clearRememberedLogin()) {
                                return;
                        }
                        SessionManager.logout();

                        Main.showLogin();
                });

                Button quitButton = new Button(AppText.text("Quit"));
                AppTheme.styleSecondaryButton(quitButton);
                quitButton.setOnAction(event -> Main.quitAndRememberLogin());

                VBox root = new VBox(20);

                root.setPadding(
                                new Insets(40));

                root.setAlignment(
                                Pos.CENTER);
                AppTheme.applyBackground(root);

                root.getChildren().addAll(
                                title,
                                welcome,
                                playButton,
                                playOnlineButton,
                                replayButton,
                                logoutButton,
                                quitButton);

                return new Scene(root);
        }
}