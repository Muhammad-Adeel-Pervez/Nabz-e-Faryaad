package nabz.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import nabz.controller.LoginController;
import nabz.domain.User;

import java.util.function.Consumer;

public class LoginPane extends StackPane {
    public LoginPane(LoginController controller, Consumer<User> onLoggedIn) {
        Node logo = Branding.fullLogo(116);
        Label subtitle = UiUtil.muted("Smart Clinic Management, Appointment and Triage System");

        TextField username = new TextField();
        username.setPromptText("Username");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        Button login = UiUtil.primary("Log in");
        login.setMaxWidth(Double.MAX_VALUE);
        Label hint = UiUtil.muted("Demo logins: reception / recep123, nurse / nurse123, drsara / doctor123, admin / admin123");
        hint.getStyleClass().add("login-hint");

        Runnable doLogin = () -> UiUtil.guard(() -> {
            User user = controller.login(username.getText(), password.getText());
            password.clear();
            onLoggedIn.accept(user);
        });
        login.setOnAction(e -> doLogin.run());
        password.setOnAction(e -> doLogin.run());
        username.setOnAction(e -> password.requestFocus());

        VBox card = new VBox(12, logo, subtitle, username, password, login, hint);
        card.getStyleClass().add("login-card");
        card.setMaxWidth(430);
        card.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        card.setAlignment(Pos.CENTER_LEFT);
        setAlignment(Pos.CENTER);
        getChildren().add(card);
        getStyleClass().add("login-background");
    }
}
