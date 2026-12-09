package com.demo.VulnTrack;

import com.demo.VulnTrack.service.IInventarioService;

import javafx.scene.control.Dialog;
import javafx.stage.Window;

public final class EditarActivo {
    private EditarActivo() {
    }

    public static Dialog<Activo> crear(Window propietario, IInventarioService servicio, Activo activo) {
        return new AgregarActivo(propietario, servicio, activo);
    }
}
