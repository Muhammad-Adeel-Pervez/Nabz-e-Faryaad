package nabz.ui;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.io.IOException;
import java.io.InputStream;

/** Loads the Nabz e Faryaad logo. If an image is missing, a plain text title is shown, so the program still starts. */
public final class Branding {
    private Branding() {
    }

    /** The full logo (seal + Nabz-e + Urdu Faryaad) with the given height in pixels. */
    public static Node fullLogo(double height) {
        ImageView view = view("/images/logo.png", height);
        if (view != null) {
            return view;
        }
        Label fallback = new Label("Nabz e Faryaad");
        fallback.getStyleClass().add("app-title");
        return fallback;
    }

    /** The round seal only, for the window icon. */
    public static Image icon() {
        return load("/images/mark.png", 0);
    }

    private static ImageView view(String path, double height) {
        Image image = load(path, height * 2); // loaded at double size, so it stays sharp on high resolution screens
        if (image == null) {
            return null;
        }
        ImageView view = new ImageView(image);
        view.setFitHeight(height);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    private static Image load(String path, double requestedHeight) {
        try (InputStream in = Branding.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            return requestedHeight > 0 ? new Image(in, 0, requestedHeight, true, true) : new Image(in);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
