package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Auditoria;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.config.DatabaseConfig;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class AuditoriaRepository {
    private final DatabaseConfig db;

    public AuditoriaRepository(DatabaseConfig db) {
        this.db = db;
    }

    public List<Auditoria> listar() {
        Cuenta cuenta = Seguridad.cuenta();
        if (!cuenta.administraCuentas() && cuenta.rol() != Rol.ESPECIALISTA)
            throw new SecurityException("Tu cuenta no puede consultar auditorías.");
        try (var c = db.getConnection(); var p = Sql.preparar(c, """
                SELECT TOP (250) a.Id, a.Fecha, a.Accion, a.Entidad, actor.Nombre, equipo.Especialistas, a.Detalle
                FROM dbo.Auditoria a LEFT JOIN dbo.Cuenta actor ON actor.Id=a.CuentaId
                OUTER APPLY (
                    SELECT STRING_AGG(CONVERT(NVARCHAR(MAX), c.Nombre), N', ')
                    FROM dbo.AuditoriaEspecialista x JOIN dbo.Cuenta c ON c.Id=x.EspecialistaId
                    WHERE x.AuditoriaId=a.Id
                ) equipo(Especialistas)
                WHERE ?=1 OR EXISTS (
                    SELECT 1 FROM dbo.AuditoriaEspecialista x WHERE x.AuditoriaId=a.Id AND x.EspecialistaId=?
                )
                ORDER BY a.Id DESC
                """, cuenta.administraCuentas() ? 1 : 0, cuenta.id()); var r = p.executeQuery()) {
            List<Auditoria> eventos = new ArrayList<>();
            while (r.next())
                eventos.add(new Auditoria(r.getLong(1), r.getTimestamp(2).toLocalDateTime(), r.getString(3), r.getString(4), r.getString(5), r.getString(6), r.getString(7)));
            return List.copyOf(eventos);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public List<Cuenta> especialistas() {
        Seguridad.rol(Rol.ESPECIALISTA);
        try (var c = db.getConnection(); var p = Sql.preparar(c, """
                SELECT c.* FROM dbo.Especialista e JOIN dbo.Cuenta c ON c.Id=e.CuentaId
                WHERE e.Activa=1 ORDER BY e.Nombre, e.CuentaId
                """); var r = p.executeQuery()) {
            List<Cuenta> especialistas = new ArrayList<>();
            while (r.next()) especialistas.add(AutenticacionRepository.leer(r));
            return List.copyOf(especialistas);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public long registrar(String accion, String detalle, Set<Long> participantes) {
        Cuenta actor = Seguridad.cuenta();
        if (actor.rol() != Rol.ESPECIALISTA)
            throw new SecurityException("Se requiere el rol Especialista para generar una auditoría.");
        String titulo = TicketRepository.texto(accion, 50, "Acción");
        String texto = TicketRepository.texto(detalle, 2000, "Detalle");
        try (var c = db.getConnection()) {
            c.setAutoCommit(false);
            try {
                long id = Sql.id(c, """
                        SET NOCOUNT ON;
                        DECLARE @ids TABLE (Id BIGINT);
                        INSERT dbo.Auditoria(CuentaId,Accion,Entidad,RegistroId,Detalle)
                        OUTPUT INSERTED.Id INTO @ids VALUES (?,?,'Auditoria',0,?);
                        SELECT Id FROM @ids;
                        """, actor.id(), titulo, texto);
                for (Long participante : participantes) {
                    if (participante != actor.id() && Sql.ejecutar(c, """
                            INSERT dbo.AuditoriaEspecialista(AuditoriaId,EspecialistaId)
                            SELECT ?, CuentaId FROM dbo.Especialista WHERE CuentaId=? AND Activa=1
                            """, id, participante) != 1)
                        throw new IllegalArgumentException("Uno de los participantes dejó de ser un especialista activo.");
                }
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
}
