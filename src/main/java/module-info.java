module com.fm.assman {
    requires javafx.controls;
    requires com.fasterxml.jackson.databind;
    requires java.desktop;   // BufferedImage + ImageIO (export PNG des colonnes FMRTE)

    // Nécessaire pour JavaFX (Application.launch via réflexion)
    opens com.fm.assman to javafx.graphics;

    // Nécessaire pour la sérialisation Jackson
    opens com.fm.assman.entities to com.fasterxml.jackson.databind;
}
