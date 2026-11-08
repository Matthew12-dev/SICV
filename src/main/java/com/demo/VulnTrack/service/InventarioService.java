package com.demo.VulnTrack.service;
import com.demo.VulnTrack.Activo;
import com.demo.VulnTrack.TipoActivo;
import com.demo.VulnTrack.repository.IActivoRepository;

import com.demo.VulnTrack.config.DatabaseConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class InventarioService implements IInventarioService {
    private final IActivoRepository repository;

    public InventarioService(IActivoRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public List<Activo> listar() {
        return repository.listar();
    }

    public Activo registrar(String hostname, String ip, TipoActivo tipo, String responsable) {
        return registrar(hostname, ip, tipo, responsable, "", "", "", "");
    }

    public Activo registrar(String hostname, String ip, TipoActivo tipo, String responsable,
                            String mac, String serial, String area, String areaId) {
        return repository.guardar(validar(0, hostname, ip, tipo, responsable, mac, serial, area, areaId));
    }

    public Activo editar(long id, String hostname, String ip, TipoActivo tipo, String responsable,
                         String mac, String serial, String area, String areaId) {
        validarId(id);
        return repository.editar(validar(id, hostname, ip, tipo, responsable, mac, serial, area, areaId));
    }

    public void eliminar(long id) { validarId(id); repository.eliminar(id); }

    private void validarId(long id) {
        if (id <= 0) throw new IllegalArgumentException("Selecciona un activo válido.");
    }

    private String texto(String valor, int limite, String campo) {
        String limpio = valor == null ? "" : valor.strip();
        if (limpio.length() > limite) throw new IllegalArgumentException(campo + " admite hasta " + limite + " caracteres.");
        return limpio;
    }

    private Activo validar(long id, String hostname, String ip, TipoActivo tipo, String responsable,
                           String mac, String serial, String area, String areaId) {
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
        String direccionMac = texto(mac, 17, "Dirección MAC").toUpperCase(java.util.Locale.ROOT).replace('-', ':');
        if (!direccionMac.isEmpty() && !direccionMac.matches("[0-9A-F]{2}(:[0-9A-F]{2}){5}"))
            throw new IllegalArgumentException("MAC inválida. Ejemplo: AA:BB:CC:DD:EE:FF.");
        return new Activo(id, hostname.strip(), direccion, tipo, responsable.strip(), direccionMac,
                texto(serial, 100, "Serial"), texto(area, 150, "Área"), texto(areaId, 50, "Área ID"));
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
