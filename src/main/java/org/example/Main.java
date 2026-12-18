package org.example;

import org.example.controller.GrantController;
import org.example.view.GrantView;

import javax.swing.SwingUtilities;
import java.nio.file.Path;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GrantView view = new GrantView();
            new GrantController(view, Path.of("").toAbsolutePath());
            view.setVisible(true);
        });
    }
}