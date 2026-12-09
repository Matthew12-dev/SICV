package com.demo.VulnTrack;

import com.demo.VulnTrack.service.IAutenticacionService;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public final class LoginController {
    private final IAutenticacionService service;

    public LoginController(IAutenticacionService service) {
        this.service = java.util.Objects.requireNonNull(service);
    }

    @FXML
    private TextField usuario;
    @FXML
    private PasswordField clave;
    @FXML
    private Label error;
    @FXML
    private VBox formulario;
    private Stage stage;

    public void configurar(Stage stage) {
        this.stage = stage;
    }

    @FXML
    private void entrar() {
        String nombre = usuario.getText();
        char[] password = clave.getText().toCharArray();
        clave.clear();
        formulario.setDisable(true);
        error.setText("Verificando credenciales…");
        Ui.tarea(() -> service.entrar(nombre, password), cuenta -> {
            formulario.setDisable(false);
            LoginView.principal(stage);
        }, ex -> {
            formulario.setDisable(false);
            error.setText(ex.getMessage());
        });
    }
}
