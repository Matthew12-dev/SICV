package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Activo;
import com.demo.VulnTrack.ActivoEmpresa;
import com.demo.VulnTrack.ActivoEmpresa.*;
import com.demo.VulnTrack.Area;
import com.demo.VulnTrack.CategoriaSoftware;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.EstadoVulnerabilidad;
import com.demo.VulnTrack.PersistenciaException;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.Software;
import com.demo.VulnTrack.TipoActivo;
import com.demo.VulnTrack.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class CatalogoRepository {
    private final DatabaseConfig db;

    public CatalogoRepository(DatabaseConfig db) {
        this.db = Objects.requireNonNull(db);
    }

    public List<ActivoEmpresa> listar(Categoria categoria) {
        Seguridad.cuenta();
        String filtro = categoria == null ? "" : " WHERE Categoria=?";
        Object[] parametros = categoria == null ? new Object[0] : new Object[]{categoria.name()};
        try (var c = db.getConnection()) {
            return consultar(c, "SELECT * FROM dbo.vActivoEmpresaVisible" + filtro + " ORDER BY Nombre, Id", CatalogoRepository::activo, parametros);
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    public List<Instalacion> instalaciones() {
        Seguridad.cuenta();
        try (var c = db.getConnection()) {
            return consultar(c, "SELECT * FROM dbo.vInstalacionCatalogoVisible ORDER BY Equipo, Nombre, SwId", CatalogoRepository::instalacion);
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    public void vincularProducto(long swId, Long productoId) {
        Seguridad.rol(Rol.TECNICO);
        try (var c = db.getConnection(); var p = Sql.preparar(c, "EXEC dbo.VincularProductoInstalacion ?,?", swId, productoId)) {
            p.execute();
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 51607) throw new SecurityException(ex.getMessage(), ex);
            if (ex.getErrorCode() == 51608) throw new IllegalArgumentException(ex.getMessage(), ex);
            throw fallo(ex);
        }
    }

    public List<Area> areas() {
        Seguridad.rol(Rol.USUARIO, Rol.TECNICO);
        try (var c = db.getConnection()) {
            return consultar(c, """
                    SELECT a.AreaId, a.NombreArea, a.CuentaId, c.Nombre
                    FROM dbo.Area a LEFT JOIN dbo.Cuenta c ON c.Id=a.CuentaId
                    ORDER BY CASE WHEN a.AreaId=N'' THEN 0 ELSE 1 END, a.NombreArea, a.AreaId
                    """, r -> new Area(r.getString(1), r.getString(2), r.getObject(3, Long.class), r.getString(4)));
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    public List<Cuenta> cuentasParaAsociar() {
        Seguridad.rol(Rol.TECNICO);
        try (var c = db.getConnection()) {
            return consultar(c, "SELECT * FROM dbo.Cuenta WHERE Activa=1 ORDER BY Nombre, Id", AutenticacionRepository::leer);
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    public void guardarArea(Area area, boolean nueva) {
        escribir((c, actor) -> {
            try (var p = Sql.preparar(c, "SELECT 1 FROM dbo.Cuenta WHERE Id=? AND Activa=1", area.cuentaId()); var r = p.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("Selecciona una cuenta activa.");
            }
            exigirCambio(Sql.ejecutar(c, nueva ? "INSERT dbo.Area(NombreArea, CuentaId, AreaId) VALUES (?,?,?)" : "UPDATE dbo.Area SET NombreArea=?, CuentaId=? WHERE AreaId=?", area.nombre(), area.cuentaId(), area.id()));
            Sql.auditar(c, actor, nueva ? "AGREGAR" : "EDITAR", "Area", 0, area.id() + " · " + area.nombre());
            return null;
        });
    }

    public Ficha ficha(long id) {
        Cuenta cuenta = Seguridad.cuenta();
        try (var c = db.getConnection()) {
            ActivoEmpresa activo = uno(c, "SELECT * FROM dbo.vActivoEmpresaVisible WHERE Id=?", CatalogoRepository::activo, id);
            Datos detalle = detalle(c, activo);
            List<Relacion> relaciones = consultar(c, """
                    SELECT r.OrigenId, r.DestinoId, r.Tipo, a.*
                    FROM dbo.ActivoRelacion r JOIN dbo.vActivoEmpresaVisible a
                      ON a.Id=CASE WHEN r.OrigenId=? THEN r.DestinoId ELSE r.OrigenId END
                    WHERE r.OrigenId=? OR r.DestinoId=? ORDER BY a.Nombre, a.Id, r.Tipo
                    """, r -> new Relacion(r.getLong("OrigenId"), r.getLong("DestinoId"), TipoRelacion.valueOf(r.getString("Tipo")), activo(r)), id, id, id);
            String alcance = switch (activo.categoria()) {
                case HARDWARE -> "i.EquipoCatalogoId=?";
                case SOFTWARE -> "i.ActivoSoftwareId=?";
                case SERVICIO ->
                        "EXISTS (SELECT 1 FROM dbo.ServicioInstalacion si WHERE si.ServicioId=? AND si.SwId=i.SwId)";
                case INFORMACION, PERSONA -> null;
            };
            if (alcance == null) return new Ficha(activo, detalle, relaciones, List.of(), List.of());
            List<Instalacion> instalaciones = consultar(c, "SELECT i.* FROM dbo.vInstalacionCatalogoVisible i WHERE " + alcance + " ORDER BY i.Equipo, i.Nombre, i.SwId", CatalogoRepository::instalacion, id);
            return new Ficha(activo, detalle, relaciones, instalaciones, incidencias(c, cuenta, alcance, id));
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    private Datos detalle(Connection c, ActivoEmpresa activo) throws SQLException {
        long id = activo.id();
        return switch (activo.categoria()) {
            case HARDWARE -> uno(c, """
                    SELECT i.Id, i.Hostname, i.DireccionIp, i.Tipo, i.Responsable, i.DireccionMac, i.Serial, a.Area, a.AreaId
                    FROM dbo.Inventario i JOIN dbo.vActivoEmpresaVisible a ON a.EquipoId=i.Id WHERE a.Id=?
                    """, r -> new Hardware(new Activo(r.getLong("Id"), r.getString("Hostname"), r.getString("DireccionIp"), TipoActivo.valueOf(r.getString("Tipo")), r.getString("Responsable"), r.getString("DireccionMac"), r.getString("Serial"), r.getString("Area"), r.getString("AreaId"))), id);
            case INFORMACION ->
                    uno(c, "SELECT Confidencialidad, Ubicacion FROM dbo.ActivoInformacion WHERE ActivoId=?", r -> new Informacion(Confidencialidad.valueOf(r.getString(1)), r.getString(2)), id);
            case SOFTWARE ->
                    uno(c, "SELECT TipoSoftware, Fabricante FROM dbo.ActivoSoftware WHERE ActivoId=?", r -> new Producto(CategoriaSoftware.valueOf(r.getString(1)), r.getString(2)), id);
            case PERSONA ->
                    uno(c, "SELECT Funcion, Contacto, CuentaId FROM dbo.ActivoPersona WHERE ActivoId=?", r -> new Persona(r.getString(1), r.getString(2), r.getObject(3, Long.class)), id);
            case SERVICIO ->
                    uno(c, "SELECT Modalidad, Proveedor, Referencia FROM dbo.ActivoServicio WHERE ActivoId=?", r -> new Servicio(Modalidad.valueOf(r.getString(1)), r.getString(2), r.getString(3)), id);
        };
    }

    private List<Incidencia> incidencias(Connection c, Cuenta cuenta, String alcance, long id) throws SQLException {
        String sql = """
                SELECT i.*, h.Id AS HallazgoId, h.Estado AS EstadoHallazgo, v.Cve, v.Titulo,
                       t.Id AS TicketId, t.Estado AS EstadoTicket
                FROM dbo.vInstalacionCatalogoVisible i JOIN dbo.Hallazgo h ON h.SwId=i.SwId
                JOIN dbo.Vulnerabilidad v ON v.Id=h.VulnerabilidadId
                LEFT JOIN dbo.Ticket t ON t.HallazgoId=h.Id
                  AND (?='USUARIO' OR (?='TECNICO' AND t.TecnicoId=?) OR (?='ESPECIALISTA' AND EXISTS (SELECT 1 FROM dbo.TicketEspecialista x WHERE x.TicketId=t.Id AND x.EspecialistaId=?)))
                WHERE (? <> 'ESPECIALISTA' OR t.Id IS NOT NULL) AND
                """ + alcance + " ORDER BY i.Equipo, i.Nombre, h.Id, t.Id DESC";
        String rol = cuenta.rol().name();
        return consultar(c, sql, r -> new Incidencia(instalacion(r), r.getLong("HallazgoId"), r.getString("Cve"), r.getString("Titulo"), EstadoVulnerabilidad.valueOf(r.getString("EstadoHallazgo")), r.getObject("TicketId", Long.class), r.getString("EstadoTicket")), rol, rol, cuenta.id(), rol, cuenta.id(), rol, id);
    }

    public long guardar(ActivoEmpresa activo, Datos datos) {
        return escribir((c, actor) -> {
            long id = activo.id();
            if (id == 0) {
                id = Sql.id(c, """
                        INSERT dbo.ActivoEmpresa(Categoria, Nombre, Area, AreaId, Responsable, Estado, Criticidad)
                        OUTPUT INSERTED.Id VALUES(?,?,?,?,?,?,?)
                        """, activo.categoria().name(), activo.nombre(), activo.area(), activo.areaId(), activo.responsable(), activo.estado().name(), activo.criticidad().name());
            } else {
                int actualizados = activo.categoria() == Categoria.HARDWARE ? Sql.ejecutar(c, "UPDATE dbo.ActivoEmpresa SET Estado=?, Criticidad=? WHERE Id=? AND Categoria='HARDWARE'", activo.estado().name(), activo.criticidad().name(), id) : Sql.ejecutar(c, """
                        UPDATE dbo.ActivoEmpresa SET Nombre=?, Area=?, AreaId=?, Responsable=?, Estado=?, Criticidad=?
                        WHERE Id=? AND Categoria=?
                        """, activo.nombre(), activo.area(), activo.areaId(), activo.responsable(), activo.estado().name(), activo.criticidad().name(), id, activo.categoria().name());
                exigirCambio(actualizados);
            }
            guardarDetalle(c, id, activo, datos);
            Sql.auditar(c, actor, activo.id() == 0 ? "AGREGAR" : "EDITAR", "ActivoEmpresa", id, activo.nombre());
            return id;
        });
    }

    private void guardarDetalle(Connection c, long id, ActivoEmpresa activo, Datos datos) throws SQLException {
        boolean nuevo = activo.id() == 0;
        int filas = switch (datos) {
            case Hardware hardware -> 1;
            case Informacion informacion ->
                    Sql.ejecutar(c, nuevo ? "INSERT dbo.ActivoInformacion(Confidencialidad, Ubicacion, ActivoId) VALUES (?,?,?)" : "UPDATE dbo.ActivoInformacion SET Confidencialidad=?, Ubicacion=? WHERE ActivoId=?", informacion.confidencialidad().name(), informacion.ubicacion(), id);
            case Persona persona ->
                    Sql.ejecutar(c, nuevo ? "INSERT dbo.ActivoPersona(Funcion, Contacto, CuentaId, ActivoId) VALUES (?,?,?,?)" : "UPDATE dbo.ActivoPersona SET Funcion=?, Contacto=?, CuentaId=? WHERE ActivoId=?", persona.funcion(), persona.contacto(), persona.cuentaId(), id);
            case Servicio servicio ->
                    Sql.ejecutar(c, nuevo ? "INSERT dbo.ActivoServicio(Modalidad, Proveedor, Referencia, ActivoId) VALUES (?,?,?,?)" : "UPDATE dbo.ActivoServicio SET Modalidad=?, Proveedor=?, Referencia=? WHERE ActivoId=?", servicio.modalidad().name(), servicio.proveedor(), servicio.referencia(), id);
            case Producto producto ->
                    Sql.ejecutar(c, nuevo ? "INSERT dbo.ActivoSoftware(NombreProducto, TipoSoftware, Fabricante, ActivoId) VALUES (?,?,?,?)" : "UPDATE dbo.ActivoSoftware SET NombreProducto=?, TipoSoftware=?, Fabricante=? WHERE ActivoId=?", activo.nombre(), producto.tipo().name(), producto.fabricante(), id);
        };
        exigirCambio(filas);
        if (!nuevo && datos instanceof Producto producto) {
            Sql.ejecutar(c, """
                    UPDATE dbo.Software SET Nombre=?, Categoria=? WHERE ActivoSoftwareId=? AND (Nombre<>? OR Categoria<>?)
                    """, activo.nombre(), producto.tipo().name(), id, activo.nombre(), producto.tipo().name());
        }
    }

    public void vincular(ActivoEmpresa origen, TipoRelacion tipo, ActivoEmpresa destino) {
        escribir((c, actor) -> {
            Sql.ejecutar(c, "INSERT dbo.ActivoRelacion(OrigenId, OrigenCategoria, DestinoId, DestinoCategoria, Tipo) VALUES(?,?,?,?,?)", origen.id(), origen.categoria().name(), destino.id(), destino.categoria().name(), tipo.name());
            Sql.auditar(c, actor, "VINCULAR", "ActivoEmpresa", origen.id(), tipo.name() + " · #" + destino.id());
            return null;
        });
    }

    public void desvincular(Relacion relacion) {
        escribir((c, actor) -> {
            exigirCambio(Sql.ejecutar(c, "DELETE dbo.ActivoRelacion WHERE OrigenId=? AND DestinoId=? AND Tipo=?", relacion.origenId(), relacion.destinoId(), relacion.tipo().name()));
            Sql.auditar(c, actor, "DESVINCULAR", "ActivoEmpresa", relacion.origenId(), relacion.tipo().name() + " · #" + relacion.destinoId());
            return null;
        });
    }

    public void guardarInstalacion(long servicioId, long swId, boolean vincular) {
        escribir((c, actor) -> {
            exigirCambio(Sql.ejecutar(c, vincular ? "INSERT dbo.ServicioInstalacion(ServicioId, SwId) VALUES(?,?)" : "DELETE dbo.ServicioInstalacion WHERE ServicioId=? AND SwId=?", servicioId, swId));
            Sql.auditar(c, actor, vincular ? "VINCULAR" : "DESVINCULAR", "ActivoEmpresa", servicioId, "SW-ID " + swId);
            return null;
        });
    }

    private static ActivoEmpresa activo(ResultSet r) throws SQLException {
        return new ActivoEmpresa(r.getLong("Id"), Categoria.valueOf(r.getString("Categoria")), r.getString("Nombre"), r.getString("Area"), r.getString("AreaId"), r.getString("Responsable"), Estado.valueOf(r.getString("Estado")), Criticidad.valueOf(r.getString("Criticidad")));
    }

    private static Instalacion instalacion(ResultSet r) throws SQLException {
        Software software = new Software(r.getLong("ActivoId"), r.getLong("SwId"), CategoriaSoftware.valueOf(r.getString("Categoria")), r.getString("Nombre"), r.getString("Version"), r.getString("Estado"));
        return new Instalacion(software, r.getLong("EquipoCatalogoId"), r.getString("Equipo"), r.getLong("ActivoSoftwareId"));
    }

    private static <T> T uno(Connection c, String sql, Leer<T> leer, long id) throws SQLException {
        try (var p = Sql.preparar(c, sql, id); var r = p.executeQuery()) {
            if (!r.next()) throw new IllegalArgumentException("La ficha ya no está disponible. Actualiza el catálogo.");
            return leer.leer(r);
        }
    }

    private static <T> List<T> consultar(Connection c, String sql, Leer<T> leer, Object... argumentos) throws SQLException {
        try (var p = Sql.preparar(c, sql, argumentos); var r = p.executeQuery()) {
            List<T> filas = new ArrayList<>();
            while (r.next()) filas.add(leer.leer(r));
            return List.copyOf(filas);
        }
    }

    private <T> T escribir(Escribir<T> operacion) {
        Cuenta actor = Seguridad.cuenta();
        if (actor.rol() != Rol.TECNICO) throw new SecurityException("Tu rol permite consultar el catálogo.");
        try (var c = db.getConnection()) {
            c.setAutoCommit(false);
            try {
                T retorno = operacion.escribir(c, actor.id());
                c.commit();
                return retorno;
            } catch (SQLException | RuntimeException ex) {
                try {
                    c.rollback();
                } catch (SQLException reversa) {
                    ex.addSuppressed(reversa);
                }
                throw ex;
            }
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    private static void exigirCambio(int filas) {
        if (filas != 1) throw new IllegalArgumentException("El registro ya no está disponible. Actualiza la vista.");
    }

    private static RuntimeException fallo(SQLException ex) {
        return switch (ex.getErrorCode()) {
            case 207, 208 -> new PersistenciaException("El catálogo requiere aplicar sql/migrar-modelo-er.sql.", ex);
            case 547 ->
                    new IllegalArgumentException("Uno de los registros vinculados ya no existe o la relación es incompatible.", ex);
            case 2601, 2627 ->
                    new IllegalArgumentException("Ese producto, vínculo o cuenta asociada ya está registrado.", ex);
            default -> Sql.fallo(ex);
        };
    }

    @FunctionalInterface
    private interface Leer<T> {
        T leer(ResultSet fila) throws SQLException;
    }

    @FunctionalInterface
    private interface Escribir<T> {
        T escribir(Connection c, long actor) throws SQLException;
    }
}
