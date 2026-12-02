package com.demo.VulnTrack;

import com.demo.VulnTrack.service.IAutenticacionService;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import java.util.Objects;

public final class LoginController {
    private final IAutenticacionService service;
    @FXML private TextField usuario;
    @FXML private PasswordField clave;
    @FXML private Label error;
    @FXML private VBox formulario;
    private Stage stage;

    public LoginController(IAutenticacionService service) { this.service = Objects.requireNonNull(service); }
    public void configurar(Stage stage) { this.stage = stage; }

    @FXML private void entrar() {
        String nombre = usuario.getText();
        if (nombre == null || nombre.isBlank()) {
            error.setText("Ingresa tu usuario o correo.");
            usuario.requestFocus();
            return;
        }
        if (clave.getText().isEmpty()) {
            error.setText("Ingresa tu contraseña.");
            clave.requestFocus();
            return;
        }
        char[] password = clave.getText().toCharArray();
        clave.clear();
        formulario.setDisable(true);
        error.setText("Verificando credenciales.");
        Ui.tarea(() -> service.entrar(nombre, password), cuenta -> {
            formulario.setDisable(false);
            LoginView.principal(stage);
        }, ex -> {
            formulario.setDisable(false);
            String mensaje = ex == null ? null : ex.getMessage();
            error.setText(mensaje == null || mensaje.isBlank()
                    ? "No se pudo iniciar sesión. Inténtalo de nuevo." : mensaje);
            clave.requestFocus();
        });
    }
}
