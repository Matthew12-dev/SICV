package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.CategoriaSoftware;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.InformeMitigacion;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.Software;
import com.demo.VulnTrack.Ticket;

import com.demo.VulnTrack.config.DatabaseConfig;

import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public final class TicketRepository implements ITicketRepository {
    private final DatabaseConfig dbConfig;

    public TicketRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    private static final String SELECT = "SELECT t.*,ct.Nombre Tecnico,ce.Nombre Especialista,a.Hostname Activo,a.AreaId AreaId,s.Nombre Software,s.Version VersionSoftware,v.Titulo Vulnerabilidad FROM dbo.Ticket t JOIN dbo.Cuenta ct ON ct.Id=t.TecnicoId JOIN dbo.Cuenta ce ON ce.Id=t.EspecialistaId JOIN dbo.Hallazgo h ON h.Id=t.HallazgoId JOIN dbo.Vulnerabilidad v ON v.Id=h.VulnerabilidadId JOIN dbo.Software s ON s.SwId=h.SwId JOIN dbo.Inventario a ON a.Id=s.ActivoId ";

    public List<Ticket> listar() {
        Cuenta u = Seguridad.cuenta();
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, SELECT + "WHERE (?='USUARIO' OR (?='TECNICO' AND t.TecnicoId=?) OR (?='ESPECIALISTA' AND EXISTS(SELECT 1 FROM dbo.TicketEspecialista x WHERE x.TicketId=t.Id AND x.EspecialistaId=?))) ORDER BY t.Id DESC", u.rol().name(), u.rol().name(), u.id(), u.rol().name(), u.id()); ResultSet r = p.executeQuery()) {
            List<Ticket> lista = new ArrayList<>();
            while (r.next()) lista.add(leer(r));
            return lista;
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public int carga(long especialista) {
        Seguridad.rol(Rol.TECNICO);
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT COUNT(*) FROM dbo.Ticket t JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id WHERE x.EspecialistaId=? AND t.Estado IN('PENDIENTE','EN_ATENCION','PENDIENTE_VALIDACION')", especialista); ResultSet r = p.executeQuery()) {
            r.next();
            return r.getInt(1);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public Software software(long ticket) {
        Ticket t = listar().stream().filter(a -> a.id() == ticket).findFirst().orElseThrow(() -> new SecurityException("Ticket fuera de tu alcance."));
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT s.* FROM dbo.Software s JOIN dbo.Hallazgo h ON h.SwId=s.SwId WHERE h.Id=?", t.hallazgoId()); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new IllegalArgumentException("Software no disponible.");
            return new Software(r.getLong("ActivoId"), r.getLong("SwId"), CategoriaSoftware.valueOf(r.getString("Categoria")), r.getString("Nombre"), r.getString("Version"), r.getString("Estado"));
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public List<Cuenta> especialistas(long hallazgo) {
        Seguridad.rol(Rol.TECNICO);
        Seguridad.hallazgo(hallazgo);
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT c.* FROM dbo.Cuenta c WHERE c.Rol='ESPECIALISTA' AND c.Activa=1 ORDER BY c.Nombre"); ResultSet r = p.executeQuery()) {
            List<Cuenta> lista = new ArrayList<>();
            while (r.next()) lista.add(AutenticacionRepository.leer(r));
            return lista;
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public long crear(long hallazgo, long especialista, String descripcion, String prioridad, LocalDate objetivo) {
        Seguridad.rol(Rol.TECNICO);
        Seguridad.hallazgo(hallazgo);
        Cuenta u = Seguridad.cuenta();
        texto(descripcion, 2000, "Descripción");
        if (!Set.of("BAJA", "MEDIA", "ALTA", "URGENTE").contains(prioridad))
            throw new IllegalArgumentException("Prioridad inválida.");
        if (objetivo == null || objetivo.isBefore(LocalDate.now()))
            throw new IllegalArgumentException("La fecha objetivo no puede estar en el pasado.");
        if (especialistas(hallazgo).stream().noneMatch(c -> c.id() == especialista))
            throw new SecurityException("El especialista no está activo o no tiene el rol requerido.");
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement p = Sql.preparar(c, "SELECT Estado FROM dbo.Hallazgo WITH(UPDLOCK,HOLDLOCK) WHERE Id=?", hallazgo); ResultSet r = p.executeQuery()) {
                    if (!r.next() || !r.getString(1).equals("NO_MITIGADO"))
                        throw new IllegalArgumentException("El hallazgo debe estar NO MITIGADO.");
                }
                long id = Sql.id(c, "SET NOCOUNT ON; DECLARE @ids TABLE (Id BIGINT); INSERT dbo.Ticket(HallazgoId,TecnicoId,EspecialistaId,Descripcion,Prioridad,FechaObjetivo,Estado) OUTPUT INSERTED.Id INTO @ids VALUES(?,?,?,?,?,?,'PENDIENTE'); SELECT Id FROM @ids;", hallazgo, u.id(), especialista, descripcion.strip(), prioridad, java.sql.Date.valueOf(objetivo));
                Sql.auditar(c, u.id(), "PENDIENTE", "Ticket", id, "Solicitud creada");
                c.commit();
                return id;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    private Ticket bloquear(Connection c, long id) throws SQLException {
        Cuenta u = Seguridad.cuenta();
        Ticket t;
        try (PreparedStatement p = Sql.preparar(c, SELECT.replace("dbo.Ticket t ", "dbo.Ticket t WITH(UPDLOCK,HOLDLOCK) ") + "WHERE t.Id=?", id); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new SecurityException("Ticket no disponible en tu alcance.");
            t = leer(r);
        }
        if (u.rol() == Rol.USUARIO || (u.rol() == Rol.TECNICO && t.tecnicoId() != u.id()) || (u.rol() == Rol.ESPECIALISTA && !esMiembro(c, id, u.id())))
            throw new SecurityException("El ticket no está asignado a tu cuenta.");
        return t;
    }

    private boolean esMiembro(Connection c, long ticket, long especialista) throws SQLException {
        try (PreparedStatement p = Sql.preparar(c, "SELECT 1 FROM dbo.TicketEspecialista WHERE TicketId=? AND EspecialistaId=?", ticket, especialista); ResultSet r = p.executeQuery()) {
            return r.next();
        }
    }

    @Override
    public List<Cuenta> equipo(long ticket) {
        if (listar().stream().noneMatch(t -> t.id() == ticket))
            throw new SecurityException("No tienes acceso al ticket.");
        try (Connection c = dbConfig.getConnection()) {
            return miembros(c, ticket);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    private List<Cuenta> miembros(Connection c, long ticket) throws SQLException {
        try (PreparedStatement p = Sql.preparar(c, """
                SELECT c.* FROM dbo.TicketEspecialista x JOIN dbo.Cuenta c ON c.Id=x.EspecialistaId
                JOIN dbo.Ticket t ON t.Id=x.TicketId WHERE x.TicketId=?
                ORDER BY CASE WHEN t.EspecialistaId=c.Id THEN 0 ELSE 1 END, c.Nombre, c.Id
                """, ticket); ResultSet r = p.executeQuery()) {
            List<Cuenta> miembros = new ArrayList<>();
            while (r.next()) miembros.add(AutenticacionRepository.leer(r));
            return miembros;
        }
    }

    @Override
    public void guardarEquipo(long id, Set<Long> anterior, Set<Long> seleccionado) {
        Seguridad.rol(Rol.TECNICO);
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try {
                Ticket t = bloquear(c, id);
                if (!Set.of("PENDIENTE", "EN_ATENCION", "PENDIENTE_VALIDACION").contains(t.estado()))
                    throw new IllegalArgumentException("Solo se puede modificar el equipo de un ticket activo.");
                Set<Long> actual = new LinkedHashSet<>(miembros(c, id).stream().map(Cuenta::id).toList());
                if (!actual.equals(anterior))
                    throw new IllegalArgumentException("El equipo cambió. Vuelve a abrir el formulario.");
                if (!seleccionado.contains(t.especialistaId()))
                    throw new IllegalArgumentException("El especialista principal debe permanecer en el equipo.");

                for (Long miembro : actual) {
                    if (!seleccionado.contains(miembro))
                        Sql.ejecutar(c, "DELETE dbo.TicketEspecialista WHERE TicketId=? AND EspecialistaId=?", id, miembro);
                }
                for (Long miembro : seleccionado) {
                    if (!actual.contains(miembro))
                        Sql.ejecutar(c, "INSERT dbo.TicketEspecialista(TicketId,EspecialistaId) VALUES(?,?)", id, miembro);
                }
                if (!actual.equals(seleccionado)) {
                    String comentario = "Especialistas del equipo: " + seleccionado.stream().sorted().map(String::valueOf).collect(java.util.stream.Collectors.joining(", "));
                    if (comentario.length() > 2000)
                        comentario = "Equipo actualizado: " + seleccionado.size() + " especialistas.";
                    historial(c, id, Seguridad.cuenta().id(), t.estado(), t.estado(), comentario);
                }
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public void transicion(long id, String accion, String comentario, Long destino) {
        Cuenta u = Seguridad.cuenta();
        texto(comentario, 2000, "Comentario");
        if (Set.of("VALIDAR", "DEVOLVER", "REABRIR").contains(accion)) {
            Seguridad.rol(Rol.TECNICO);
            try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "EXEC dbo.RevisarMitigacion ?,?,?,?", u.id(), id, accion, comentario)) {
                p.execute();
                return;
            } catch (SQLException ex) {
                if (ex.getErrorCode() >= 51000) throw new IllegalArgumentException(ex.getMessage(), ex);
                throw Sql.fallo(ex);
            }
        }
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try {
                Ticket t = bloquear(c, id);
                String siguiente;
                if (u.rol() == Rol.ESPECIALISTA && t.especialistaId() != u.id())
                    throw new SecurityException("Solo el especialista principal puede aceptar o rechazar el ticket.");
                if (accion.equals("ACEPTAR") && u.rol() == Rol.ESPECIALISTA && t.estado().equals("PENDIENTE"))
                    siguiente = "EN_ATENCION";
                else if (accion.equals("RECHAZAR") && u.rol() == Rol.ESPECIALISTA && t.estado().equals("PENDIENTE"))
                    siguiente = "RECHAZADO";
                else if (accion.equals("CANCELAR") && u.rol() == Rol.TECNICO && Set.of("PENDIENTE", "RECHAZADO", "EN_ATENCION").contains(t.estado()))
                    siguiente = "CANCELADO";
                else if (accion.equals("REASIGNAR") && u.rol() == Rol.TECNICO && Set.of("PENDIENTE", "RECHAZADO", "EN_ATENCION").contains(t.estado())) {
                    if (destino == null || especialistas(t.hallazgoId()).stream().noneMatch(e -> e.id() == destino))
                        throw new SecurityException("Selecciona un especialista activo.");
                    Sql.ejecutar(c, "UPDATE dbo.Ticket SET EspecialistaId=? WHERE Id=?", destino, id);
                    siguiente = "PENDIENTE";
                } else throw new SecurityException("Tu rol o el estado actual no permiten esa transición.");
                Sql.ejecutar(c, "UPDATE dbo.Ticket SET Estado=? WHERE Id=?", siguiente, id);
                historial(c, id, u.id(), t.estado(), siguiente, comentario);
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public void eliminar(long id) {
        Cuenta cuenta = Seguridad.cuenta();
        if (cuenta.rol() != Rol.TECNICO)
            throw new SecurityException("Solo el técnico asignado puede eliminar el ticket.");
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "EXEC dbo.EliminarTicket ?,?", cuenta.id(), id)) {
            p.execute();
        } catch (SQLException ex) {
            throw switch (ex.getErrorCode()) {
                case 51500 -> new SecurityException(ex.getMessage(), ex);
                case 51501 -> new IllegalArgumentException(ex.getMessage(), ex);
                default -> Sql.fallo(ex);
            };
        }
    }

    public void presentar(long id, InformeMitigacion informe) {
        Seguridad.rol(Rol.ESPECIALISTA);
        Cuenta u = Seguridad.cuenta();
        texto(informe.accion(), 100, "Acción");
        texto(informe.detalle(), 4000, "Detalle");
        texto(informe.metodo(), 2000, "Método de verificación");
        texto(informe.resultado(), 2000, "Resultado");
        texto(informe.riesgo(), 2000, "Riesgo residual");
        texto(informe.evidencia(), 2000, "Evidencia o referencia");
        if (informe.versionAnterior() == null || informe.versionAnterior().length() > 100 || informe.versionPosterior() == null || informe.versionPosterior().length() > 100)
            throw new IllegalArgumentException("Las versiones admiten hasta 100 caracteres.");
        if (informe.fecha() == null || informe.fecha().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La fecha de intervención es obligatoria y no puede ser futura.");
        for (InformeMitigacion.Adjunto adjunto : informe.adjuntos()) {
            byte[] archivo = adjunto.contenido();
            if ((archivo.length > 5242880 || adjunto.nombre() == null || !adjunto.nombre().matches("(?i)[^/\\\\]{1,240}\\.(png|jpg|jpeg|pdf|txt|log)")))
                throw new IllegalArgumentException("Adjunta un archivo PNG, JPG, PDF, TXT o LOG de hasta 5 MB.");
        }
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try {
                Ticket t = bloquear(c, id);
                if (!t.estado().equals("EN_ATENCION"))
                    throw new IllegalArgumentException("Primero debes aceptar el ticket.");
                long informeId = Sql.id(c, "INSERT dbo.InformeMitigacion(TicketId,EspecialistaId,Accion,Detalle,VersionAnterior,VersionPosterior,FechaIntervencion,MetodoVerificacion,ResultadoVerificacion,RiesgoResidual,Evidencia) OUTPUT INSERTED.Id VALUES(?,?,?,?,?,?,?,?,?,?,?)", id, u.id(), informe.accion(), informe.detalle(), informe.versionAnterior(), informe.versionPosterior(), java.sql.Date.valueOf(informe.fecha()), informe.metodo(), informe.resultado(), informe.riesgo(), informe.evidencia());
                if (informe.adjuntos().isEmpty()) {
                    Sql.ejecutar(c, "INSERT dbo.EvidenciaTicket(InformeId,Nombre,Contenido) VALUES(?,?,?)", informeId, "referencia.txt", informe.evidencia().getBytes(StandardCharsets.UTF_8));
                } else {
                    for (InformeMitigacion.Adjunto adjunto : informe.adjuntos())
                        Sql.ejecutar(c, "INSERT dbo.EvidenciaTicket(InformeId,Nombre,Contenido) VALUES(?,?,?)", informeId, adjunto.nombre(), adjunto.contenido());
                }
                Sql.ejecutar(c, "UPDATE dbo.Ticket SET Estado='PENDIENTE_VALIDACION' WHERE Id=?", id);
                historial(c, id, u.id(), t.estado(), "PENDIENTE_VALIDACION", "Informe #" + informeId + " presentado con evidencia");
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public String detalle(long id) {
        if (listar().stream().noneMatch(t -> t.id() == id)) throw new SecurityException("No tienes acceso al ticket.");
        StringBuilder s = new StringBuilder();
        try (Connection c = dbConfig.getConnection()) {
            List<Cuenta> equipo = miembros(c, id);
            if (!equipo.isEmpty()) {
                s.append("Equipo de atención\n");
                equipo.forEach(cuenta -> s.append("• ").append(cuenta.nombre()).append('\n'));
                s.append('\n');
            }
            try (PreparedStatement p = Sql.preparar(c, "SELECT h.*,c.Nombre FROM dbo.HistorialTicket h JOIN dbo.Cuenta c ON c.Id=h.CuentaId WHERE TicketId=? ORDER BY h.Id", id); ResultSet r = p.executeQuery()) {
                while (r.next())
                    s.append(r.getTimestamp("FechaUtc")).append(" UTC · ").append(r.getString("Nombre")).append(" · ").append(r.getString("EstadoAnterior")).append(" → ").append(r.getString("EstadoNuevo")).append("\n").append(r.getString("Comentario")).append("\n\n");
            }
            try (PreparedStatement p = Sql.preparar(c, "SELECT * FROM dbo.InformeMitigacion WHERE TicketId=? ORDER BY Id", id); ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    s.append("INFORME #").append(r.getLong("Id")).append("\n");
                    for (String campo : new String[]{"Accion", "Detalle", "VersionAnterior", "VersionPosterior", "FechaIntervencion", "MetodoVerificacion", "ResultadoVerificacion", "RiesgoResidual", "Evidencia"})
                        s.append(campo).append(": ").append(r.getString(campo)).append("\n");
                    s.append("\n");
                }
            }
            return s.toString();
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public Map<Long, String> adjuntos(long ticket) {
        if (listar().stream().noneMatch(t -> t.id() == ticket))
            throw new SecurityException("No tienes acceso al ticket.");
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT e.Id,e.Nombre FROM dbo.EvidenciaTicket e JOIN dbo.InformeMitigacion i ON i.Id=e.InformeId WHERE i.TicketId=?", ticket); ResultSet r = p.executeQuery()) {
            Map<Long, String> m = new LinkedHashMap<>();
            while (r.next()) m.put(r.getLong(1), r.getString(2));
            return m;
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public byte[] descargar(long ticket, long evidencia) {
        if (!adjuntos(ticket).containsKey(evidencia)) throw new SecurityException("Evidencia no autorizada.");
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT Contenido FROM dbo.EvidenciaTicket WHERE Id=?", evidencia); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new IllegalArgumentException("Evidencia no disponible.");
            return r.getBytes(1);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    private void historial(Connection c, long id, long u, String anterior, String siguiente, String comentario) throws SQLException {
        Sql.ejecutar(c, "INSERT dbo.HistorialTicket(TicketId,CuentaId,EstadoAnterior,EstadoNuevo,Comentario) VALUES(?,?,?,?,?)", id, u, anterior, siguiente, comentario);
        Sql.auditar(c, u, siguiente, "Ticket", id, comentario);
    }

    private Ticket leer(ResultSet r) throws SQLException {
        return new Ticket(r.getLong("Id"), r.getLong("HallazgoId"), r.getLong("TecnicoId"), r.getLong("EspecialistaId"), r.getString("Tecnico"), r.getString("Especialista"), r.getString("Activo"), r.getString("Software"), r.getString("Vulnerabilidad"), r.getString("Estado"), r.getString("Prioridad"), r.getDate("FechaObjetivo").toLocalDate(), r.getString("Descripcion"), r.getString("VersionSoftware"));
    }

    public static String texto(String s, int max, String nombre) {
        if (s == null || s.isBlank() || s.length() > max)
            throw new IllegalArgumentException(nombre + " es obligatorio y admite hasta " + max + " caracteres.");
        return s.strip();
    }
}
