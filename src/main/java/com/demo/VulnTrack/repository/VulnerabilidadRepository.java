package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.CvssProcedencia;
import com.demo.VulnTrack.EstadoVulnerabilidad;
import com.demo.VulnTrack.PersistenciaException;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.Sesion;
import com.demo.VulnTrack.Severidad;
import com.demo.VulnTrack.Ticket;
import com.demo.VulnTrack.Vulnerabilidad;

import com.demo.VulnTrack.config.DatabaseConfig;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class VulnerabilidadRepository implements IVulnerabilidadRepository {
    private final DatabaseConfig dbConfig;

    public VulnerabilidadRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    private static final String SELECT = "SELECT h.Id, h.VulnerabilidadId, h.SwId, v.Cve, v.Cwe, v.Titulo, v.Severidad, v.Score, v.CvssVersion, v.CvssVector, v.CvssFuente, v.CvssTipo, v.CvssConsultaUtc, h.Estado, h.FechaDeteccion, h.Observaciones FROM dbo.Hallazgo h JOIN dbo.Vulnerabilidad v ON v.Id=h.VulnerabilidadId ";

    public List<Vulnerabilidad> listar(long swId) {
        Seguridad.software(swId);
        Cuenta usuario = Seguridad.cuenta();
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement(SELECT + "WHERE h.SwId=? AND (?<>'ESPECIALISTA' OR EXISTS(SELECT 1 FROM dbo.Ticket t JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id WHERE t.HallazgoId=h.Id AND x.EspecialistaId=?)) ORDER BY h.Id")) {
            q.setLong(1, swId);
            q.setString(2, usuario.rol().name());
            q.setLong(3, usuario.id());
            try (ResultSet r = q.executeQuery()) {
                List<Vulnerabilidad> lista = new ArrayList<>();
                while (r.next()) lista.add(leer(r));
                return List.copyOf(lista);
            }
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    public Vulnerabilidad guardar(Vulnerabilidad v) {
        return escribir(v, false);
    }

    public Vulnerabilidad editar(Vulnerabilidad v) {
        return escribir(v, true);
    }

    private Vulnerabilidad escribir(Vulnerabilidad v, boolean editar) {
        if (v.observaciones() == null) Seguridad.rol(Rol.TECNICO, Rol.ESPECIALISTA);
        else Seguridad.rol(Rol.TECNICO);
        Seguridad.software(v.swId());
        if (editar) Seguridad.hallazgo(v.id());
        if (!editar && v.estado() != EstadoVulnerabilidad.NO_MITIGADO)
            throw new SecurityException("La mitigación requiere un ticket validado por el Técnico.");
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try {
                long anterior = 0;
                if (editar) {
                    try (PreparedStatement q = c.prepareStatement("SELECT VulnerabilidadId,Estado FROM dbo.Hallazgo WITH (UPDLOCK) WHERE SwId=? AND Id=?")) {
                        q.setLong(1, v.swId());
                        q.setLong(2, v.id());
                        try (ResultSet r = q.executeQuery()) {
                            if (!r.next()) throw ausente();
                            anterior = r.getLong(1);
                            if (!r.getString(2).equals(v.estado().name()))
                                throw new SecurityException("El estado solo cambia mediante validación del ticket.");
                        }
                    }
                }
                long definicion = 0;
                CvssProcedencia procedencia = v.procedencia();
                if (!v.cve().isEmpty()) {
                    try (PreparedStatement q = c.prepareStatement("""
                            SELECT Id,Severidad,Score,CvssVersion,CvssVector,CvssFuente,CvssTipo,CvssConsultaUtc
                            FROM dbo.Vulnerabilidad WITH (UPDLOCK,HOLDLOCK) WHERE Cve=?
                            """)) {
                        q.setString(1, v.cve());
                        try (ResultSet r = q.executeQuery()) {
                            if (r.next()) {
                                definicion = r.getLong("Id");
                                if (definicion != anterior && procedencia == null && mismaEvaluacion(r, v)) {
                                    procedencia = leerProcedencia(r);
                                }
                            }
                        }
                    }
                }
                // Las definiciones sin CVE se reutilizan solo cuando pertenecen al mismo hallazgo.
                if (definicion == 0 && v.cve().isEmpty() && anterior > 0) {
                    try (PreparedStatement q = c.prepareStatement("SELECT Id FROM dbo.Vulnerabilidad WHERE Id=? AND Cve IS NULL AND NOT EXISTS (SELECT 1 FROM dbo.Hallazgo WHERE VulnerabilidadId=? AND Id<>?)")) {
                        q.setLong(1, anterior);
                        q.setLong(2, anterior);
                        q.setLong(3, v.id());
                        try (ResultSet r = q.executeQuery()) {
                            if (r.next()) definicion = anterior;
                        }
                    }
                }
                String sql = definicion == 0 ? "INSERT dbo.Vulnerabilidad(Cve,Cwe,Titulo,Severidad,Score,CvssVersion,CvssVector,CvssFuente,CvssTipo,CvssConsultaUtc) OUTPUT INSERTED.Id VALUES(?,?,?,?,?,?,?,?,?,?)" : "UPDATE dbo.Vulnerabilidad SET Cve=?,Cwe=?,Titulo=?,Severidad=?,Score=?,CvssVersion=?,CvssVector=?,CvssFuente=?,CvssTipo=?,CvssConsultaUtc=? OUTPUT INSERTED.Id WHERE Id=?";
                try (PreparedStatement q = c.prepareStatement(sql)) {
                    q.setString(1, v.cve().isEmpty() ? null : v.cve());
                    q.setString(2, v.cwe());
                    q.setNString(3, v.titulo());
                    q.setString(4, v.severidad() == null ? null : v.severidad().name());
                    q.setBigDecimal(5, v.score());
                    CvssProcedencia p = procedencia;
                    q.setString(6, p == null ? null : p.version());
                    q.setNString(7, p == null ? null : p.vector());
                    q.setNString(8, p == null ? null : p.fuente());
                    q.setString(9, p == null ? null : p.tipo());
                    q.setTimestamp(10, p == null ? null : Timestamp.from(p.fechaConsulta()), java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")));
                    if (definicion > 0) q.setLong(11, definicion);
                    try (ResultSet r = q.executeQuery()) {
                        if (!r.next()) throw ausente();
                        definicion = r.getLong(1);
                    }
                }
                sql = editar
                        ? "UPDATE dbo.Hallazgo SET VulnerabilidadId=?, FechaDeteccion=?, Observaciones=COALESCE(?,Observaciones) OUTPUT INSERTED.Id WHERE SwId=? AND Id=?"
                        : "INSERT dbo.Hallazgo(VulnerabilidadId,Estado,FechaDeteccion,Observaciones,SwId) OUTPUT INSERTED.Id VALUES(?,?,?,?,?)";
                long id;
                sql = "SET NOCOUNT ON; DECLARE @ids TABLE(Id BIGINT); " + sql.replace("OUTPUT INSERTED.Id", "OUTPUT INSERTED.Id INTO @ids") + "; SELECT Id FROM @ids;";
                try (PreparedStatement q = c.prepareStatement(sql)) {
                    q.setLong(1, definicion);
                    if (editar) {
                        q.setDate(2, Date.valueOf(v.fechaDeteccion()));
                        q.setNString(3, v.observaciones());
                        q.setLong(4, v.swId());
                        q.setLong(5, v.id());
                    } else {
                        q.setString(2, v.estado().name());
                        q.setDate(3, Date.valueOf(v.fechaDeteccion()));
                        q.setNString(4, v.observaciones());
                        q.setLong(5, v.swId());
                    }
                    try (ResultSet r = q.executeQuery()) {
                        if (!r.next()) throw ausente();
                        id = r.getLong(1);
                    }
                }
                Sql.auditar(c, Sesion.exigir().id(), editar ? "EDITAR" : "AGREGAR", "Hallazgo", id, "SW-ID " + v.swId());
                c.commit();
                try (PreparedStatement p = Sql.preparar(c, SELECT + "WHERE h.Id=?", id); ResultSet r = p.executeQuery()) {
                    r.next();
                    return leer(r);
                }
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627)
                throw new IllegalArgumentException("Esta vulnerabilidad ya está registrada en el software.", ex);
            if (ex.getErrorCode() == 547)
                throw new IllegalArgumentException("El software ya no existe o los datos no son válidos. Actualiza la vista.", ex);
            throw fallo(ex);
        }
    }

    public void eliminar(long swId, long id) {
        Seguridad.rol(Rol.TECNICO);
        Seguridad.software(swId);
        Seguridad.hallazgo(id);
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement("DELETE dbo.Hallazgo WHERE SwId=? AND Id=?")) {
            q.setLong(1, swId);
            q.setLong(2, id);
            if (q.executeUpdate() != 1) throw ausente();
            Sql.auditar(c, Sesion.exigir().id(), "ELIMINAR", "Hallazgo", id, "SW-ID " + swId);
        } catch (SQLException ex) {
            throw fallo(ex);
        }
    }

    private Vulnerabilidad leer(ResultSet r) throws SQLException {
        return new Vulnerabilidad(r.getLong("Id"), r.getLong("VulnerabilidadId"), r.getLong("SwId"), r.getString("Cve") == null ? "" : r.getString("Cve"), r.getString("Cwe"), r.getString("Titulo"), r.getString("Severidad") == null ? null : Severidad.valueOf(r.getString("Severidad")), r.getBigDecimal("Score"), EstadoVulnerabilidad.valueOf(r.getString("Estado")), r.getDate("FechaDeteccion").toLocalDate(), leerProcedencia(r), r.getNString("Observaciones"));
    }

    private boolean mismaEvaluacion(ResultSet r, Vulnerabilidad v) throws SQLException {
        var score = r.getBigDecimal("Score");
        return score != null && v.score() != null && score.compareTo(v.score()) == 0 && java.util.Objects.equals(r.getString("Severidad"), v.severidad() == null ? null : v.severidad().name());
    }

    private CvssProcedencia leerProcedencia(ResultSet r) throws SQLException {
        String version = r.getString("CvssVersion");
        if (version == null) return null;
        return new CvssProcedencia(version, r.getString("CvssVector"), r.getString("CvssFuente"), r.getString("CvssTipo"), r.getTimestamp("CvssConsultaUtc", java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))).toInstant());
    }

    private IllegalArgumentException ausente() {
        return new IllegalArgumentException("La vulnerabilidad ya no existe en este software. Actualiza la vista.");
    }

    private PersistenciaException fallo(SQLException ex) {
        return new PersistenciaException("No se pudo completar la operación de vulnerabilidades en SQL Server.", ex);
    }
}
