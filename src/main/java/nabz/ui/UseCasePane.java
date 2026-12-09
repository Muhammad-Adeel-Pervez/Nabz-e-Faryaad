package nabz.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/** Base of every screen. It has a title and a body. The main window calls refresh() when the tab is opened. */
public abstract class UseCasePane extends BorderPane {
    private final String title;

    protected UseCasePane(String title, String description) {
        this.title = title;
        VBox top = new VBox(2, UiUtil.heading(title), UiUtil.muted(description));
        top.setPadding(new Insets(16, 20, 8, 20));
        setTop(top);
    }

    protected void setBody(Node body) {
        VBox wrapper = new VBox(body);
        wrapper.setPadding(new Insets(8, 20, 20, 20));
        ScrollPane scroll = new ScrollPane(wrapper);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("edge-to-edge");
        setCenter(scroll);
    }

    public String getTitle() { return title; }

    /** Loads fresh data. Screens that show lists override this. */
    public void refresh() {
    }
}
