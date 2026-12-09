package com.demo.VulnTrack;

import java.util.List;

public record ActivoEmpresa(long id, Categoria categoria, String nombre, String area, String areaId, String responsable,
                            Estado estado, Criticidad criticidad) {
    @Override
    public String toString() {
        return nombre + " · " + categoria + " · #" + id;
    }

    public enum Categoria {
        INFORMACION("Información"), HARDWARE("Hardware"), SOFTWARE("Software"), PERSONA("Persona"), SERVICIO("Servicio");

        private final String texto;

        Categoria(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    public enum Estado {
        ACTIVO("Activo"), RETIRADO("Retirado");

        private final String texto;

        Estado(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    public enum Criticidad {
        SIN_CLASIFICAR("Sin clasificar"), BAJA("Baja"), MEDIA("Media"), ALTA("Alta"), CRITICA("Crítica");

        private final String texto;

        Criticidad(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    public enum Confidencialidad {
        PUBLICA("Pública"), INTERNA("Interna"), CONFIDENCIAL("Confidencial"), RESTRINGIDA("Restringida");

        private final String texto;

        Confidencialidad(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    public enum Modalidad {
        INTERNO("Interno"), EXTERNO("Externo");

        private final String texto;

        Modalidad(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    public sealed interface Datos permits Hardware, Producto, Informacion, Persona, Servicio {
    }

    public record Hardware(Activo equipo) implements Datos {
    }

    public record Producto(CategoriaSoftware tipo, String fabricante) implements Datos {
    }

    public record Informacion(Confidencialidad confidencialidad, String ubicacion) implements Datos {
    }

    public record Persona(String funcion, String contacto, Long cuentaId) implements Datos {
    }

    public record Servicio(Modalidad modalidad, String proveedor, String referencia) implements Datos {
    }

    public enum TipoRelacion {
        DEPENDE_DE("Depende de", "Soporta a"), PROCESA("Procesa", "Procesado por"), ALMACENA("Almacena", "Almacenado en"), RESPONSABLE_DE("Responsable de", "Tiene como responsable a");

        private final String directa;
        private final String inversa;

        TipoRelacion(String directa, String inversa) {
            this.directa = directa;
            this.inversa = inversa;
        }

        public String etiqueta(boolean desdeOrigen) {
            return desdeOrigen ? directa : inversa;
        }

        public boolean admite(Categoria origen, Categoria destino) {
            return switch (this) {
                case DEPENDE_DE ->
                        origen == Categoria.SERVICIO && (destino == Categoria.HARDWARE || destino == Categoria.SOFTWARE);
                case PROCESA ->
                        (origen == Categoria.SERVICIO || origen == Categoria.SOFTWARE) && destino == Categoria.INFORMACION;
                case ALMACENA ->
                        (origen == Categoria.HARDWARE || origen == Categoria.SOFTWARE) && destino == Categoria.INFORMACION;
                case RESPONSABLE_DE -> origen == Categoria.PERSONA && destino != Categoria.PERSONA;
            };
        }
    }

    public record Relacion(long origenId, long destinoId, TipoRelacion tipo, ActivoEmpresa relacionado) {
        public String etiqueta(long activoId) {
            return tipo.etiqueta(origenId == activoId);
        }
    }

    public record Instalacion(Software software, long equipoId, String equipo, long productoId) {
        @Override
        public String toString() {
            return software.nombre() + " " + software.version() + " · " + equipo + " · SW-ID " + software.swId();
        }
    }

    public record Incidencia(Instalacion instalacion, long hallazgoId, String cve, String titulo,
                             EstadoVulnerabilidad estado, Long ticketId, String estadoTicket) {
    }

    public record Ficha(ActivoEmpresa activo, Datos datos, List<Relacion> relaciones, List<Instalacion> instalaciones,
                        List<Incidencia> incidencias) {
    }
}
