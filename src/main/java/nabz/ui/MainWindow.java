package nabz.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import nabz.app.AppContext;
import nabz.domain.User;

import java.time.LocalTime;

/** The window after login. It shows only the screens of the user's role. */
public class MainWindow extends BorderPane {
    private final Label notice = new Label();

    public MainWindow(AppContext app, User user, Runnable onLogout) {
        Node logo = Branding.fullLogo(54);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        String where = user.getLocationToday();
        Label who = new Label(user.getName() + "  |  " + user.getRole() + (where.isEmpty() ? "" : "  |  " + where));
        who.getStyleClass().add("header-user");
        Button logout = new Button("Log out");
        logout.setOnAction(e -> onLogout.run());
        HBox header = new HBox(14, logo, spacer, who, logout);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header-bar");
        setTop(header);

        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        for (UseCasePane pane : ScreenFactory.forRole(user.getScreenKey(), app)) {
            Tab tab = new Tab(pane.getTitle(), pane);
            tab.setOnSelectionChanged(e -> {
                if (tab.isSelected()) {
                    pane.refresh();
                }
            });
            tabs.getTabs().add(tab);
        }
        setCenter(tabs);
        if (!tabs.getTabs().isEmpty()) {
            ((UseCasePane) tabs.getTabs().get(0).getContent()).refresh();
        }

        notice.getStyleClass().add("notice");
        notice.setVisible(false);
        notice.setManaged(false);
        HBox footer = new HBox(notice);
        footer.setPadding(new Insets(0));
        setBottom(footer);
    }

    /** Message from the delay timer, for example: appointments were moved. */
    public void setNotice(String text) {
        notice.setText(text + "  (" + LocalTime.now().format(UiUtil.TIME) + ")");
        notice.setVisible(true);
        notice.setManaged(true);
    }
}
