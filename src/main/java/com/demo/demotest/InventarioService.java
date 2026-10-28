package com.demo.demotest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class InventarioService {
    private final ActivoRepository repository;

    public InventarioService(ActivoRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public List<Activo> listar() {
        return repository.listar();
    }

    public Activo registrar(String hostname, String ip, TipoActivo tipo, String responsable) {
        List<String> faltantes = new ArrayList<>();
        if (hostname == null || hostname.isBlank()) faltantes.add("Hostname");
        if (ip == null || ip.isBlank()) faltantes.add("Dirección IP");
        if (tipo == null) faltantes.add("Tipo de activo");
        if (responsable == null || responsable.isBlank()) faltantes.add("Responsable");
        if (!faltantes.isEmpty()) {
            throw new IllegalArgumentException("Complete los campos: " + String.join(", ", faltantes) + ".");
        }
        String direccion = ip.strip();
        if (hostname.strip().length() > 255 || responsable.strip().length() > 200) {
            throw new IllegalArgumentException("Hostname admite hasta 255 caracteres y Responsable hasta 200.");
        }
        validarIp(direccion);
        return repository.guardar(hostname.strip(), direccion, tipo, responsable.strip());
    }

    private void validarIp(String ip) {
        String[] octetos = ip.split("\\.", -1);
        if (octetos.length != 4) throw ipInvalida();
        for (String octeto : octetos) {
            if (!octeto.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(octeto) > 255) {
                throw ipInvalida();
            }
        }
        int primero = Integer.parseInt(octetos[0]);
        // Política del inventario: excluir rangos especiales, multicast y reservados.
        if (primero == 0 || primero == 127 || primero >= 224) {
            throw new IllegalArgumentException("Use una IPv4 unicast de un equipo; se excluyen los rangos 0, 127 y 224–255 en el primer octeto.");
        }
    }

    private IllegalArgumentException ipInvalida() {
        return new IllegalArgumentException("IPv4 inválida. Ejemplo: 192.168.1.50 (sin ceros iniciales).");
    }
}
