:on error exit
-- En SQLCMD, definir VtUsuarioPassword, VtTecnicoPassword y VtEspecialistaPassword.
USE [VULNTRACK];
GO
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF CONVERT(int, SERVERPROPERTY('IsIntegratedSecurityOnly')) = 1
    THROW 51700, 'La instancia debe aceptar autenticación SQL.', 1;

IF SUSER_ID(N'VulnTrack_usuario') IS NULL
    CREATE LOGIN [VulnTrack_usuario] WITH PASSWORD = '$(VtUsuarioPassword)',
        DEFAULT_DATABASE = [VULNTRACK], CHECK_POLICY = ON;
IF SUSER_ID(N'VulnTrack_tecnico') IS NULL
    CREATE LOGIN [VulnTrack_tecnico] WITH PASSWORD = '$(VtTecnicoPassword)',
        DEFAULT_DATABASE = [VULNTRACK], CHECK_POLICY = ON;
IF SUSER_ID(N'VulnTrack_especialista') IS NULL
    CREATE LOGIN [VulnTrack_especialista] WITH PASSWORD = '$(VtEspecialistaPassword)',
        DEFAULT_DATABASE = [VULNTRACK], CHECK_POLICY = ON;

IF DATABASE_PRINCIPAL_ID(N'VulnTrack_usuario') IS NULL
    CREATE USER [VulnTrack_usuario] FOR LOGIN [VulnTrack_usuario];
IF DATABASE_PRINCIPAL_ID(N'VulnTrack_tecnico') IS NULL
    CREATE USER [VulnTrack_tecnico] FOR LOGIN [VulnTrack_tecnico];
IF DATABASE_PRINCIPAL_ID(N'VulnTrack_especialista') IS NULL
    CREATE USER [VulnTrack_especialista] FOR LOGIN [VulnTrack_especialista];

IF DATABASE_PRINCIPAL_ID(N'vt_usuario') IS NULL CREATE ROLE [vt_usuario] AUTHORIZATION dbo;
IF DATABASE_PRINCIPAL_ID(N'vt_tecnico') IS NULL CREATE ROLE [vt_tecnico] AUTHORIZATION dbo;
IF DATABASE_PRINCIPAL_ID(N'vt_especialista') IS NULL CREATE ROLE [vt_especialista] AUTHORIZATION dbo;

IF IS_ROLEMEMBER(N'vt_usuario', N'VulnTrack_usuario') <> 1
    ALTER ROLE [vt_usuario] ADD MEMBER [VulnTrack_usuario];
IF IS_ROLEMEMBER(N'vt_tecnico', N'VulnTrack_tecnico') <> 1
    ALTER ROLE [vt_tecnico] ADD MEMBER [VulnTrack_tecnico];
IF IS_ROLEMEMBER(N'vt_especialista', N'VulnTrack_especialista') <> 1
    ALTER ROLE [vt_especialista] ADD MEMBER [VulnTrack_especialista];

IF SCHEMA_ID(N'acceso') IS NULL EXEC(N'CREATE SCHEMA acceso AUTHORIZATION dbo;');
IF OBJECT_ID(N'acceso.CuentaSql', N'U') IS NULL
    CREATE TABLE acceso.CuentaSql (
        LoginSid VARBINARY(85) NOT NULL PRIMARY KEY,
        CuentaId BIGINT NOT NULL UNIQUE REFERENCES dbo.Cuenta(Id),
        Rol VARCHAR(15) NOT NULL CHECK (Rol IN ('USUARIO', 'TECNICO', 'ESPECIALISTA'))
    );

DECLARE @vinculos TABLE (LoginSql SYSNAME, Usuario NVARCHAR(80), Rol VARCHAR(15));
INSERT @vinculos VALUES
    (N'VulnTrack_usuario', N'fernando.racchumi.v', 'USUARIO'),
    (N'VulnTrack_tecnico', N'jostin.apaza.v', 'TECNICO'),
    (N'VulnTrack_especialista', N'matias.adauto.b', 'ESPECIALISTA');

IF EXISTS (
    SELECT 1 FROM @vinculos v
    LEFT JOIN sys.sql_logins l ON l.name=v.LoginSql
    LEFT JOIN sys.database_principals u ON u.name=v.LoginSql AND u.sid=l.sid
    LEFT JOIN dbo.Cuenta c ON c.Usuario=v.Usuario AND c.Rol=v.Rol AND c.Activa=1
    LEFT JOIN acceso.CuentaSql x ON x.LoginSid=l.sid
    WHERE l.sid IS NULL OR l.is_disabled=1 OR u.sid IS NULL OR c.Id IS NULL
        OR (x.LoginSid IS NOT NULL AND (x.CuentaId<>c.Id OR x.Rol<>v.Rol))
) THROW 51701, 'No coincide el login SQL con el usuario y el rol activos de VulnTrack.', 1;

INSERT acceso.CuentaSql (LoginSid, CuentaId, Rol)
SELECT SUSER_SID(v.LoginSql), c.Id, v.Rol
FROM @vinculos v JOIN dbo.Cuenta c ON c.Usuario=v.Usuario
WHERE NOT EXISTS (SELECT 1 FROM acceso.CuentaSql x WHERE x.LoginSid=SUSER_SID(v.LoginSql));

-- Deja libre la función para volver a ejecutar esta migración.
IF OBJECT_ID(N'acceso.fnVisibleActivo', N'IF') IS NOT NULL
BEGIN
    ALTER SECURITY POLICY dbo.PoliticaInventario
        ALTER FILTER PREDICATE dbo.fnVisibleActivo(Id, AreaId) ON dbo.Inventario;
    DROP FUNCTION acceso.fnVisibleActivo;
END;
GO
CREATE OR ALTER FUNCTION acceso.CuentaActual()
RETURNS TABLE WITH SCHEMABINDING AS RETURN
    SELECT c.Id, c.Rol, c.CambiarClave, c.AdministraCuentas
    FROM acceso.CuentaSql x JOIN dbo.Cuenta c ON c.Id=x.CuentaId AND c.Rol=x.Rol
    WHERE x.LoginSid=SUSER_SID(ORIGINAL_LOGIN()) AND c.Activa=1;
GO
CREATE OR ALTER FUNCTION acceso.fnVisibleActivo(@Id BIGINT, @AreaId NVARCHAR(50))
RETURNS TABLE WITH SCHEMABINDING AS RETURN
    SELECT 1 AS Permitido
    WHERE
        (NOT EXISTS (SELECT 1 FROM acceso.CuentaSql x WHERE x.LoginSid=SUSER_SID(ORIGINAL_LOGIN()))
            AND EXISTS (SELECT 1 FROM dbo.fnVisibleActivo(@Id, @AreaId)))
        OR EXISTS (
            SELECT 1 FROM acceso.CuentaActual() c
            WHERE c.Rol IN ('USUARIO', 'TECNICO') OR EXISTS (
                SELECT 1 FROM dbo.TicketEspecialista x JOIN dbo.Ticket t ON t.Id=x.TicketId
                JOIN dbo.Hallazgo h ON h.Id=t.HallazgoId JOIN dbo.Software s ON s.SwId=h.SwId
                WHERE x.EspecialistaId=c.Id AND s.ActivoId=@Id
            )
        );
GO
ALTER SECURITY POLICY dbo.PoliticaInventario
    ALTER FILTER PREDICATE acceso.fnVisibleActivo(Id, AreaId) ON dbo.Inventario;
GO
CREATE OR ALTER VIEW acceso.Inventario AS
    SELECT Id, Hostname, DireccionIp, Tipo, Responsable, DireccionMac, Serial, Area, AreaId
    FROM dbo.Inventario
    WHERE EXISTS (SELECT 1 FROM acceso.CuentaActual())
    WITH CHECK OPTION;
GO
CREATE OR ALTER VIEW acceso.Software AS
    SELECT s.SwId, s.ActivoId, s.Nombre, s.Version, s.Estado, s.Categoria
    FROM dbo.Software s
    WHERE EXISTS (
        SELECT 1 FROM acceso.CuentaActual() c
        WHERE c.Rol IN ('USUARIO', 'TECNICO') OR EXISTS (
            SELECT 1 FROM dbo.Hallazgo h JOIN dbo.Ticket t ON t.HallazgoId=h.Id
            JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id
            WHERE x.EspecialistaId=c.Id AND h.SwId=s.SwId
        )
    )
    WITH CHECK OPTION;
GO
CREATE OR ALTER VIEW acceso.Hallazgo AS
    SELECT h.Id, h.SwId, h.VulnerabilidadId, h.Estado, h.FechaDeteccion, h.Observaciones
    FROM dbo.Hallazgo h
    WHERE EXISTS (SELECT 1 FROM acceso.Software s WHERE s.SwId=h.SwId)
    WITH CHECK OPTION;
GO
CREATE OR ALTER VIEW acceso.Vulnerabilidad AS
    SELECT v.Id, v.Cve, v.Cwe, v.Titulo, v.Severidad, v.Score, v.CvssVersion, v.CvssVector,
           v.CvssFuente, v.CvssTipo, v.CvssConsultaUtc
    FROM dbo.Vulnerabilidad v
    WHERE EXISTS (
        SELECT 1 FROM acceso.CuentaActual() c
        WHERE c.Rol IN ('USUARIO', 'TECNICO')
            OR EXISTS (SELECT 1 FROM acceso.Hallazgo h WHERE h.VulnerabilidadId=v.Id)
    )
    WITH CHECK OPTION;
GO
CREATE OR ALTER VIEW acceso.Ticket AS
    SELECT t.Id, t.HallazgoId, t.TecnicoId, t.EspecialistaId, t.Descripcion,
           t.Prioridad, t.FechaObjetivo, t.Estado, t.CreadoUtc
    FROM dbo.Ticket t
    WHERE EXISTS (
        SELECT 1 FROM acceso.CuentaActual() c
        WHERE c.Rol='USUARIO' OR (c.Rol='TECNICO' AND t.TecnicoId=c.Id)
            OR (c.Rol='ESPECIALISTA' AND EXISTS (
                SELECT 1 FROM dbo.TicketEspecialista x WHERE x.TicketId=t.Id AND x.EspecialistaId=c.Id
            ))
    );
GO
CREATE OR ALTER VIEW acceso.InformeMitigacion AS
    SELECT i.Id, i.TicketId, i.EspecialistaId, i.Accion, i.Detalle, i.VersionAnterior,
           i.VersionPosterior, i.FechaIntervencion, i.MetodoVerificacion,
           i.ResultadoVerificacion, i.RiesgoResidual, i.Evidencia, i.CreadoUtc
    FROM dbo.InformeMitigacion i JOIN acceso.Ticket t ON t.Id=i.TicketId;
GO
CREATE OR ALTER VIEW acceso.Correccion AS
    SELECT p.Id, p.HallazgoId, p.TecnicoId, p.Propuesta, p.Resolucion, p.RevisorId, p.FechaUtc
    FROM dbo.Correccion p JOIN acceso.Hallazgo h ON h.Id=p.HallazgoId
    WHERE EXISTS (SELECT 1 FROM acceso.CuentaActual() c
                  WHERE c.Rol='ESPECIALISTA' OR (c.Rol='TECNICO' AND c.Id=p.TecnicoId));
GO
CREATE OR ALTER VIEW acceso.Especialistas AS
    SELECT e.CuentaId, e.Nombre, e.Especialidad
    FROM dbo.Especialista e
    WHERE e.Activa=1 AND EXISTS (SELECT 1 FROM acceso.CuentaActual() WHERE Rol='TECNICO');
GO
CREATE OR ALTER PROCEDURE acceso.CrearTicket
    @HallazgoId BIGINT, @EspecialistaId BIGINT, @Descripcion NVARCHAR(2000),
    @Prioridad VARCHAR(15), @FechaObjetivo DATE
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @tecnico BIGINT=(SELECT Id FROM acceso.CuentaActual() WHERE Rol='TECNICO' AND CambiarClave=0);
    IF @tecnico IS NULL OR NULLIF(TRIM(@Descripcion), N'') IS NULL
        OR @Prioridad IS NULL OR @Prioridad NOT IN ('BAJA','MEDIA','ALTA','URGENTE')
        OR @FechaObjetivo IS NULL OR @FechaObjetivo<CONVERT(date, GETDATE())
        THROW 51702, 'Técnico, descripción, prioridad o fecha objetivo inválidos.', 1;

    INSERT dbo.Ticket(HallazgoId,TecnicoId,EspecialistaId,Descripcion,Prioridad,FechaObjetivo,Estado)
    SELECT Id,@tecnico,@EspecialistaId,TRIM(@Descripcion),@Prioridad,@FechaObjetivo,'PENDIENTE'
    FROM dbo.Hallazgo WITH (UPDLOCK,HOLDLOCK) WHERE Id=@HallazgoId AND Estado='NO_MITIGADO';
    IF @@ROWCOUNT<>1 THROW 51703, 'El hallazgo no existe o ya fue mitigado.', 1;
    SELECT CONVERT(bigint, SCOPE_IDENTITY()) AS TicketId;
END;
GO
CREATE OR ALTER PROCEDURE acceso.GestionarTicket
    @TicketId BIGINT, @Accion VARCHAR(15), @Comentario NVARCHAR(2000)=NULL,
    @EspecialistaDestino BIGINT=NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @actor BIGINT, @rol VARCHAR(15), @previo VARCHAR(30), @nuevo VARCHAR(30);
    SELECT @actor=Id, @rol=Rol FROM acceso.CuentaActual() WHERE CambiarClave=0;
    IF @actor IS NULL THROW 51704, 'La cuenta SQL no puede realizar esta operación.', 1;

    IF @rol='TECNICO' AND @Accion IN ('VALIDAR','DEVOLVER','REABRIR','ELIMINAR')
    BEGIN
        EXEC sys.sp_set_session_context @key=N'CuentaId', @value=@actor;
        IF @Accion='ELIMINAR' EXEC dbo.EliminarTicket @actor,@TicketId;
        ELSE EXEC dbo.RevisarMitigacion @actor,@TicketId,@Accion,@Comentario;
        RETURN;
    END;

    BEGIN TRANSACTION;
    SELECT @previo=Estado FROM dbo.Ticket WITH (UPDLOCK,HOLDLOCK)
    WHERE Id=@TicketId AND ((@rol='ESPECIALISTA' AND EspecialistaId=@actor)
                         OR (@rol='TECNICO' AND TecnicoId=@actor));
    SET @nuevo = CASE
        WHEN @rol='ESPECIALISTA' AND @previo='PENDIENTE' AND @Accion='ACEPTAR' THEN 'EN_ATENCION'
        WHEN @rol='ESPECIALISTA' AND @previo='PENDIENTE' AND @Accion='RECHAZAR' THEN 'RECHAZADO'
        WHEN @rol='TECNICO' AND @previo IN ('PENDIENTE','RECHAZADO','EN_ATENCION') AND @Accion='CANCELAR' THEN 'CANCELADO'
        WHEN @rol='TECNICO' AND @previo IN ('PENDIENTE','RECHAZADO','EN_ATENCION')
            AND @Accion='REASIGNAR' AND @EspecialistaDestino IS NOT NULL THEN 'PENDIENTE'
    END;
    IF @nuevo IS NULL OR NULLIF(TRIM(@Comentario),N'') IS NULL
        THROW 51705, 'Transición, asignación o comentario inválidos.', 1;

    IF @Accion='REASIGNAR'
        UPDATE dbo.Ticket SET Estado=@nuevo, EspecialistaId=@EspecialistaDestino WHERE Id=@TicketId;
    ELSE
        UPDATE dbo.Ticket SET Estado=@nuevo WHERE Id=@TicketId;
    INSERT dbo.HistorialTicket(TicketId,CuentaId,EstadoAnterior,EstadoNuevo,Comentario)
    VALUES(@TicketId,@actor,@previo,@nuevo,TRIM(@Comentario));
    INSERT dbo.Auditoria(CuentaId,Accion,Entidad,RegistroId,Detalle)
    VALUES(@actor,@Accion,'Ticket',@TicketId,TRIM(@Comentario));
    COMMIT TRANSACTION;
END;
GO
CREATE OR ALTER PROCEDURE acceso.RegistrarInforme
    @TicketId BIGINT, @Accion NVARCHAR(100), @Detalle NVARCHAR(4000),
    @VersionAnterior NVARCHAR(100), @VersionPosterior NVARCHAR(100), @Fecha DATE,
    @Metodo NVARCHAR(2000), @Resultado NVARCHAR(2000), @Riesgo NVARCHAR(2000),
    @Evidencia NVARCHAR(2000)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @actor BIGINT=(SELECT Id FROM acceso.CuentaActual() WHERE Rol='ESPECIALISTA' AND CambiarClave=0);
    IF @actor IS NULL OR @Fecha IS NULL OR @Fecha>CONVERT(date,GETDATE()) OR EXISTS (
        SELECT 1 FROM (VALUES(@Accion),(@Detalle),(@Metodo),(@Resultado),(@Riesgo),(@Evidencia)) v(Texto)
        WHERE NULLIF(TRIM(v.Texto), N'') IS NULL
    ) THROW 51706, 'Especialista, fecha o contenido del informe inválidos.', 1;

    BEGIN TRANSACTION;
    IF NOT EXISTS (
        SELECT 1 FROM dbo.Ticket t WITH(UPDLOCK,HOLDLOCK)
        JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id
        WHERE t.Id=@TicketId AND t.Estado='EN_ATENCION' AND x.EspecialistaId=@actor
    ) THROW 51707, 'El ticket debe estar en atención y asignado al especialista.', 1;

    INSERT dbo.InformeMitigacion(TicketId,EspecialistaId,Accion,Detalle,VersionAnterior,VersionPosterior,
                                 FechaIntervencion,MetodoVerificacion,ResultadoVerificacion,RiesgoResidual,Evidencia)
    VALUES(@TicketId,@actor,@Accion,@Detalle,@VersionAnterior,@VersionPosterior,@Fecha,@Metodo,@Resultado,@Riesgo,@Evidencia);
    DECLARE @informe BIGINT=CONVERT(bigint,SCOPE_IDENTITY());
    INSERT dbo.EvidenciaTicket(InformeId,Nombre,Contenido)
    VALUES(@informe,N'referencia.txt',CONVERT(varbinary(max),CONVERT(varchar(max),@Evidencia COLLATE Latin1_General_100_CI_AS_SC_UTF8)));
    UPDATE dbo.Ticket SET Estado='PENDIENTE_VALIDACION' WHERE Id=@TicketId;
    INSERT dbo.HistorialTicket(TicketId,CuentaId,EstadoAnterior,EstadoNuevo,Comentario)
    VALUES(@TicketId,@actor,'EN_ATENCION','PENDIENTE_VALIDACION',CONCAT(N'Informe #',@informe,N' presentado con evidencia'));
    INSERT dbo.Auditoria(CuentaId,Accion,Entidad,RegistroId,Detalle)
    VALUES(@actor,'REGISTRAR_INFORME','Ticket',@TicketId,CONCAT(N'Informe #',@informe));
    COMMIT TRANSACTION;
    SELECT @informe AS InformeId;
END;
GO
CREATE OR ALTER PROCEDURE acceso.GestionarCorreccion
    @Id BIGINT, @Texto NVARCHAR(2000)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @actor BIGINT, @rol VARCHAR(15);
    SELECT @actor=Id, @rol=Rol FROM acceso.CuentaActual() WHERE CambiarClave=0;
    IF @actor IS NULL OR NULLIF(TRIM(@Texto), N'') IS NULL
        THROW 51708, 'Cuenta SQL o texto de corrección inválidos.', 1;
    -- Para el técnico, @Id identifica el hallazgo. Para el especialista, la corrección.
    IF @rol='TECNICO'
        INSERT dbo.Correccion(HallazgoId,TecnicoId,Propuesta) VALUES(@Id,@actor,TRIM(@Texto));
    ELSE IF @rol='ESPECIALISTA'
    BEGIN
        UPDATE p SET Resolucion=TRIM(@Texto), RevisorId=@actor
        FROM dbo.Correccion p JOIN acceso.Correccion visible ON visible.Id=p.Id
        WHERE p.Id=@Id AND p.Resolucion IS NULL;
        IF @@ROWCOUNT<>1 THROW 51709, 'La corrección está resuelta o fuera de tu alcance.', 1;
    END
    ELSE THROW 51708, 'La cuenta SQL no puede gestionar correcciones.', 1;
END;
GO
GRANT CONNECT TO [vt_usuario], [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.Inventario TO [vt_usuario], [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.Software TO [vt_usuario], [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.Hallazgo TO [vt_usuario], [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.Vulnerabilidad TO [vt_usuario], [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.Ticket TO [vt_usuario], [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.InformeMitigacion TO [vt_usuario], [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.Correccion TO [vt_tecnico], [vt_especialista];
GRANT SELECT ON OBJECT::acceso.Especialistas TO [vt_tecnico];
GRANT INSERT, UPDATE, DELETE ON OBJECT::acceso.Inventario TO [vt_tecnico];
GRANT INSERT, UPDATE, DELETE ON OBJECT::acceso.Software TO [vt_tecnico];
REVOKE DELETE ON OBJECT::acceso.Vulnerabilidad FROM [vt_tecnico];
GRANT INSERT, UPDATE ON OBJECT::acceso.Vulnerabilidad TO [vt_tecnico];
GRANT INSERT, DELETE ON OBJECT::acceso.Hallazgo TO [vt_tecnico];
GRANT UPDATE ON OBJECT::acceso.Hallazgo (VulnerabilidadId, FechaDeteccion, Observaciones) TO [vt_tecnico];
GRANT EXECUTE ON OBJECT::acceso.CrearTicket TO [vt_tecnico];
GRANT EXECUTE ON OBJECT::acceso.GestionarTicket TO [vt_tecnico], [vt_especialista];
GRANT EXECUTE ON OBJECT::acceso.RegistrarInforme TO [vt_especialista];
GRANT EXECUTE ON OBJECT::acceso.GestionarCorreccion TO [vt_tecnico], [vt_especialista];
COMMIT TRANSACTION;
GO
