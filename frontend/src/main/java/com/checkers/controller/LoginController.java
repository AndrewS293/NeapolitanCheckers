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
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Circle;

public class LoginController {

    private final AuthApi authApi;

    public LoginController(AuthApi authApi) {
        this.authApi = authApi;
    }

    public Scene createScene() {

         Pane logo = createCheckersLogo();


        Label title =
                new Label(AppText.text("Neapolitan Checkers"));

        title.setStyle(
                "-fx-font-size: 28px; " +
                "-fx-font-weight: bold; -fx-text-fill: " + AppTheme.INK + ";"
        );

        Label subtitle =
                new Label(AppText.text("Sign in or create an account to play!"));
        subtitle.setStyle(
        "-fx-font-size: 14px;"
        + "-fx-text-fill: " + AppTheme.MUTED + ";"
);
        TextField usernameField =
                new TextField();

        usernameField.setPromptText(AppText.text("Username"));

        PasswordField passwordField =
                new PasswordField();

        passwordField.setPromptText(AppText.text("Password"));

        Label message =
                new Label();

        Button loginButton =
                new Button("Sign In");
        AppTheme.stylePrimaryButton(loginButton);

        Button registerButton =
                new Button(AppText.text("Create Account"));
        AppTheme.styleSecondaryButton(registerButton);

        loginButton.setOnAction(event -> {

            try {

                User user =
                        authApi.login(
                                usernameField.getText(),
                                passwordField.getText()
                        );

                SessionManager.login(user);

                Main.showMainMenu();

            } catch (Exception e) {

                message.setText(
                        AppText.text("Invalid username or password.")
                );
            }
        });

        registerButton.setOnAction(event ->
                Main.showRegister()
        );

        VBox root =
                new VBox(15);

        root.setPadding(
                new Insets(40)
        );

        root.setAlignment(
                Pos.CENTER
        );
        AppTheme.applyBackground(root);

        root.getChildren().addAll(
                logo,
                title,
                subtitle,
                new Label(AppText.text("Language")),
                AppText.languagePicker(Main::showLogin),
                usernameField,
                passwordField,
                loginButton,
                registerButton,
                message
        );

        return new Scene(root);
    }
         // Creates the checkers board logo
    private Pane createCheckersLogo() {

        Pane logo = new Pane();

        logo.setPrefSize(80, 80);
        logo.setMinSize(80, 80);
        logo.setMaxSize(80, 80);

        Rectangle background = new Rectangle(80, 80);
        background.setArcWidth(24);
        background.setArcHeight(24);
        background.setFill(Color.web(AppTheme.PRIMARY));

        logo.getChildren().add(background);

        // Creates a 4 x 4 checkers board
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {

                Rectangle square = new Rectangle(
                        12 + col * 14,
                        12 + row * 14,
                        14, 14
                );

                square.setFill(
                        (row + col) % 2 == 0
                                ? Color.web(AppTheme.BACKGROUND)
                                : Color.web("#398478")
                );

                logo.getChildren().add(square);
            }
        }

        // Adds two checker pieces
        Circle greenPiece = new Circle(33, 33, 6);
        greenPiece.setFill(Color.web(AppTheme.PRIMARY));

        Circle redPiece = new Circle(47, 47, 6);
        redPiece.setFill(Color.web(AppTheme.ACCENT));

        logo.getChildren().addAll(greenPiece, redPiece);

        return logo;
    }
}
