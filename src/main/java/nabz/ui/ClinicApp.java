package nabz.ui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import nabz.app.AppContext;
import nabz.app.DelayCheckTimer;
import nabz.domain.User;

/** The JavaFX application. It connects to the database, shows the login and then the main window. */
public class ClinicApp extends Application {
    private AppContext app;
    private DelayCheckTimer timer;
    private Stage stage;
    private MainWindow currentWindow;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        try {
            app = AppContext.start();
        } catch (RuntimeException e) {
            UiUtil.error("Cannot start the program",
                    e.getMessage() + "\n\nPlease check that Oracle is running and that db.properties is correct.");
            Platform.exit();
            return;
        }
        stage.setTitle("Nabz e Faryaad - " + app.clinic.getClinicName());
        if (Branding.icon() != null) {
            stage.getIcons().add(Branding.icon());
        }
        stage.setWidth(1150);
        stage.setHeight(760);
        showLogin();
        stage.show();

        timer = new DelayCheckTimer(app.schedulingController, Platform::runLater, moved -> {
            if (currentWindow != null) {
                currentWindow.setNotice(moved + " appointment(s) were moved because a doctor is running late.");
            }
        });
        timer.start(30);
    }

    private void showLogin() {
        currentWindow = null;
        setRoot(new LoginPane(app.loginController, this::showMain));
    }

    private void showMain(User user) {
        currentWindow = new MainWindow(app, user, () -> {
            app.loginController.logout();
            showLogin();
        });
        setRoot(currentWindow);
    }

    private void setRoot(javafx.scene.Parent root) {
        Scene scene = new Scene(root, stage.getWidth() > 0 ? stage.getWidth() : 1150, stage.getHeight() > 0 ? stage.getHeight() : 760);
        scene.getStylesheets().add(getClass().getResource("/app.css").toExternalForm());
        stage.setScene(scene);
    }

    @Override
    public void stop() {
        if (timer != null) {
            timer.stop();
        }
        if (app != null) {
            app.dataSource.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
