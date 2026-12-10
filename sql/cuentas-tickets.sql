SET
QUOTED_IDENTIFIER ON;
USE
VULNTRACK;
GO
IF OBJECT_ID('dbo.Cuenta','U') IS NULL
CREATE TABLE dbo.Cuenta
(
    Id                BIGINT IDENTITY PRIMARY KEY,
    Usuario           NVARCHAR(80) NOT NULL UNIQUE,
    Nombre            NVARCHAR(150) NOT NULL,
    Correo            NVARCHAR(200) NOT NULL UNIQUE,
    Rol               VARCHAR(15)  NOT NULL CHECK (Rol IN ('USUARIO', 'TECNICO', 'ESPECIALISTA')),
    PasswordHash      VARCHAR(255) NOT NULL,
    Activa            BIT          NOT NULL DEFAULT 1,
    AdministraCuentas BIT          NOT NULL DEFAULT 0,
    CambiarClave      BIT          NOT NULL DEFAULT 0,
    Especialidad      NVARCHAR(150) NOT NULL DEFAULT '',
    Intentos          INT          NOT NULL DEFAULT 0,
    BloqueadoHasta    DATETIME2 NULL
);
IF
OBJECT_ID('dbo.CuentaArea','U') IS NULL
CREATE TABLE dbo.CuentaArea
(
    CuentaId BIGINT NOT NULL REFERENCES dbo.Cuenta (Id),
    AreaId   NVARCHAR(50) NOT NULL,
    PRIMARY KEY (CuentaId, AreaId)
);
IF
OBJECT_ID('dbo.Auditoria','U') IS NULL
CREATE TABLE dbo.Auditoria
(
    Id         BIGINT IDENTITY PRIMARY KEY,
    CuentaId   BIGINT NULL,
    Fecha      DATETIME2   NOT NULL DEFAULT SYSUTCDATETIME(),
    Accion     VARCHAR(50) NOT NULL,
    Entidad    VARCHAR(50) NOT NULL,
    RegistroId BIGINT      NOT NULL,
    Detalle    NVARCHAR(2000) NOT NULL
);
GO
DECLARE @CuentasPrueba TABLE (
    Usuario NVARCHAR(80) PRIMARY KEY,
    UsuarioAnterior NVARCHAR(80) NOT NULL,
    Nombre NVARCHAR(150) NOT NULL,
    Correo NVARCHAR(200) NOT NULL,
    Rol VARCHAR(15) NOT NULL,
    PasswordHash VARCHAR(255) NOT NULL,
    AdministraCuentas BIT NOT NULL,
    Especialidad NVARCHAR(150) NOT NULL
);

INSERT @CuentasPrueba
    (Usuario, UsuarioAnterior, Nombre, Correo, Rol, PasswordHash, AdministraCuentas, Especialidad)
VALUES
    (N'fernando.racchumi.v', N'usuario',N'Usuario',N'usuario@vulntrack.test','USUARIO','pbkdf2-sha256$600000$61EeY0sUKykMaUe3yb7lgQ==$WOR44MngISj3cUrmHIXNrzCwMSyugV26S+JJowBTtLw=',0,N''),
    (N'jostin.apaza.v', N'tecnico',N'Tecnico',N'tecnico@vulntrack.test','TECNICO','pbkdf2-sha256$600000$lIAXaaabCFB5foED7KHAUg==$cfb4NFpkL1JmcpEkgxME42ZZkoFSyJpcrOXVQ68K5LM=',1,N''),
    (N'matias.adauto.b', N'especialista',N'Especialista',N'especialista@vulntrack.test','ESPECIALISTA','pbkdf2-sha256$600000$cx27Qs5gBK0Qw/0+RDwsCg==$KPEgd9tfsjtD504xpJCwyFNQXlBE/JQ6HZK+pYBl9JQ=',0,N'Mitigación de vulnerabilidades');

BEGIN TRY
    BEGIN TRANSACTION;

    -- Renombra las cuentas internas ya instaladas conservando su Id.
    UPDATE cuenta SET Usuario = prueba.Usuario
    FROM dbo.Cuenta AS cuenta
    JOIN @CuentasPrueba AS prueba
        ON cuenta.Usuario = prueba.UsuarioAnterior
        AND cuenta.Correo = prueba.Correo
        AND cuenta.Rol = prueba.Rol;

    INSERT dbo.Cuenta (Usuario, Nombre, Correo, Rol, PasswordHash, AdministraCuentas, Especialidad)
    SELECT prueba.Usuario, prueba.Nombre, prueba.Correo, prueba.Rol, prueba.PasswordHash,
        prueba.AdministraCuentas, prueba.Especialidad
    FROM @CuentasPrueba AS prueba
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.Cuenta AS cuenta WITH (UPDLOCK, HOLDLOCK)
        WHERE cuenta.Usuario = prueba.Usuario OR cuenta.Correo = prueba.Correo
    );

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
-- Los roles no requieren asignaciones de área. Se conservan datos históricos de CuentaArea.


IF OBJECT_ID('dbo.Ticket','U') IS NULL
BEGIN
CREATE TABLE dbo.Ticket
(
    Id             BIGINT IDENTITY PRIMARY KEY,
    HallazgoId     BIGINT      NOT NULL REFERENCES dbo.Hallazgo (Id),
    TecnicoId      BIGINT      NOT NULL REFERENCES dbo.Cuenta (Id),
    EspecialistaId BIGINT      NOT NULL REFERENCES dbo.Cuenta (Id),
    Descripcion    NVARCHAR(2000) NOT NULL,
    Prioridad      VARCHAR(15) NOT NULL,
    FechaObjetivo  DATE        NOT NULL,
    Estado         VARCHAR(30) NOT NULL CHECK (Estado IN ('PENDIENTE', 'EN_ATENCION', 'PENDIENTE_VALIDACION', 'CERRADO',
                                                          'RECHAZADO', 'CANCELADO')),
    CreadoUtc      DATETIME2   NOT NULL DEFAULT SYSUTCDATETIME()
);
CREATE UNIQUE INDEX UQ_Ticket_Activo ON dbo.Ticket (HallazgoId) WHERE Estado IN('PENDIENTE','EN_ATENCION','PENDIENTE_VALIDACION');
END;
IF
OBJECT_ID('dbo.InformeMitigacion','U') IS NULL
CREATE TABLE dbo.InformeMitigacion
(
    Id                    BIGINT IDENTITY PRIMARY KEY,
    TicketId              BIGINT    NOT NULL REFERENCES dbo.Ticket (Id),
    EspecialistaId        BIGINT    NOT NULL REFERENCES dbo.Cuenta (Id),
    Accion                NVARCHAR(100) NOT NULL,
    Detalle               NVARCHAR(4000) NOT NULL,
    VersionAnterior       NVARCHAR(100) NOT NULL,
    VersionPosterior      NVARCHAR(100) NOT NULL,
    FechaIntervencion     DATE      NOT NULL,
    MetodoVerificacion    NVARCHAR(2000) NOT NULL,
    ResultadoVerificacion NVARCHAR(2000) NOT NULL,
    RiesgoResidual        NVARCHAR(2000) NOT NULL,
    Evidencia             NVARCHAR(2000) NOT NULL,
    CreadoUtc             DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
);
IF
OBJECT_ID('dbo.EvidenciaTicket','U') IS NULL
CREATE TABLE dbo.EvidenciaTicket
(
    Id        BIGINT IDENTITY PRIMARY KEY,
    InformeId BIGINT NOT NULL REFERENCES dbo.InformeMitigacion (Id),
    Nombre    NVARCHAR(255) NOT NULL,
    Contenido VARBINARY(MAX) NOT NULL CHECK(DATALENGTH(Contenido)<=5242880)
);
IF
OBJECT_ID('dbo.HistorialTicket','U') IS NULL
CREATE TABLE dbo.HistorialTicket
(
    Id             BIGINT IDENTITY PRIMARY KEY,
    TicketId       BIGINT      NOT NULL REFERENCES dbo.Ticket (Id),
    CuentaId       BIGINT      NOT NULL REFERENCES dbo.Cuenta (Id),
    FechaUtc       DATETIME2   NOT NULL DEFAULT SYSUTCDATETIME(),
    EstadoAnterior VARCHAR(30) NOT NULL,
    EstadoNuevo    VARCHAR(30) NOT NULL,
    Comentario     NVARCHAR(2000) NOT NULL
);
IF
OBJECT_ID('dbo.Correccion','U') IS NULL
CREATE TABLE dbo.Correccion
(
    Id         BIGINT IDENTITY PRIMARY KEY,
    HallazgoId BIGINT    NOT NULL REFERENCES dbo.Hallazgo (Id),
    TecnicoId  BIGINT    NOT NULL REFERENCES dbo.Cuenta (Id),
    Propuesta  NVARCHAR(2000) NOT NULL,
    Resolucion NVARCHAR(2000) NULL,
    RevisorId  BIGINT NULL REFERENCES dbo.Cuenta(Id),
    FechaUtc   DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME()
);
GO
CREATE
OR
ALTER PROCEDURE dbo.RevisarMitigacion @CuentaId BIGINT,@TicketId BIGINT,@Accion VARCHAR (15),@Comentario NVARCHAR(2000)
    WITH EXECUTE AS OWNER
    AS
BEGIN
 SET
NOCOUNT ON;SET
XACT_ABORT ON;
BEGIN
TRANSACTION;
BEGIN TRY
IF @CuentaId<>TRY_CONVERT(BIGINT,SESSION_CONTEXT(N'CuentaId')) THROW 51013,'La sesión no corresponde al técnico.',1;
  DECLARE
@estado VARCHAR(30),@hallazgo BIGINT,@tecnico BIGINT,@area NVARCHAR(50),@nuevo VARCHAR(30);
SELECT @estado = t.Estado, @hallazgo = t.HallazgoId, @tecnico = t.TecnicoId, @area = a.AreaId
FROM dbo.Ticket t WITH(UPDLOCK,HOLDLOCK) JOIN dbo.Hallazgo h
ON h.Id=t.HallazgoId JOIN dbo.Software s ON s.SwId=h.SwId JOIN dbo.Inventario a ON a.Id=s.ActivoId
WHERE t.Id=@TicketId;
IF
@estado IS NULL OR @tecnico<>@CuentaId OR NOT EXISTS(SELECT 1 FROM dbo.Cuenta c WHERE c.Id=@CuentaId AND c.Activa=1 AND c.Rol='TECNICO') THROW 51010,'No tienes permisos para validar este ticket.',1;
  IF
NULLIF(LTRIM(RTRIM(@Comentario)),'') IS NULL THROW 51011,'Debes registrar el resultado de la validación.',1;
  IF
@Accion='VALIDAR' AND @estado='PENDIENTE_VALIDACION' AND EXISTS(SELECT 1 FROM dbo.InformeMitigacion WHERE TicketId=@TicketId)
BEGIN
   SET
@nuevo='CERRADO';
UPDATE dbo.Hallazgo
SET Estado='MITIGADO'
WHERE Id = @hallazgo;
END
ELSE IF @Accion='DEVOLVER' AND @estado='PENDIENTE_VALIDACION'
BEGIN
   SET
@nuevo='EN_ATENCION';
UPDATE dbo.Hallazgo
SET Estado='NO_MITIGADO'
WHERE Id = @hallazgo;
END
ELSE IF @Accion='REABRIR' AND @estado='CERRADO'
BEGIN
   SET
@nuevo='EN_ATENCION';
UPDATE dbo.Hallazgo
SET Estado='NO_MITIGADO'
WHERE Id = @hallazgo;
END
ELSE THROW 51012,'La transición del ticket no es válida.',1;
UPDATE dbo.Ticket
SET Estado=@nuevo
WHERE Id = @TicketId;
INSERT
dbo.HistorialTicket(TicketId,CuentaId,EstadoAnterior,EstadoNuevo,Comentario)VALUES(@TicketId,@CuentaId,@estado,@nuevo,@Comentario);
  INSERT
dbo.Auditoria(CuentaId,Accion,Entidad,RegistroId,Detalle)VALUES(@CuentaId,@Accion,'Ticket',@TicketId,@Comentario);
COMMIT;
END TRY
BEGIN CATCH
IF XACT_STATE()<>0 ROLLBACK;
  THROW;
END CATCH;
END;
GO
BEGIN
TRANSACTION;
IF
EXISTS(SELECT 1 FROM sys.security_policies WHERE name='PoliticaInventario')
 DROP
SECURITY POLICY dbo.PoliticaInventario;
GO
CREATE
OR
ALTER FUNCTION dbo.fnVisibleActivo(@Id BIGINT,@AreaId NVARCHAR(50)) RETURNS TABLE WITH SCHEMABINDING AS RETURN
SELECT 1 AS Permitido WHERE EXISTS(SELECT 1 FROM dbo.Cuenta c WHERE c.Id=CONVERT(BIGINT,SESSION_CONTEXT(N'CuentaId')) AND c.Activa=1 AND
  (c.Rol IN('USUARIO','TECNICO') OR
  (c.Rol='ESPECIALISTA' AND EXISTS(SELECT 1 FROM dbo.Ticket t JOIN dbo.Hallazgo h ON h.Id=t.HallazgoId JOIN dbo.Software s ON s.SwId=h.SwId WHERE t.EspecialistaId=c.Id AND s.ActivoId=@Id))));
GO
IF NOT EXISTS(SELECT 1 FROM sys.security_policies WHERE name='PoliticaInventario')
 EXEC('CREATE SECURITY POLICY dbo.PoliticaInventario ADD FILTER PREDICATE dbo.fnVisibleActivo(Id,AreaId) ON dbo.Inventario WITH(STATE=ON)');
COMMIT TRANSACTION;
GO
IF DATABASE_PRINCIPAL_ID('VulnTrack_inventario') IS NOT NULL
BEGIN
GRANT SELECT, INSERT, UPDATE ON dbo.Cuenta TO VulnTrack_inventario;
GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.CuentaArea TO VulnTrack_inventario;
GRANT SELECT, INSERT ON dbo.Auditoria TO VulnTrack_inventario;
GRANT SELECT, INSERT, UPDATE ON dbo.Ticket TO VulnTrack_inventario;
GRANT SELECT, INSERT ON dbo.InformeMitigacion TO VulnTrack_inventario;
GRANT SELECT, INSERT ON dbo.EvidenciaTicket TO VulnTrack_inventario;
GRANT SELECT, INSERT ON dbo.HistorialTicket TO VulnTrack_inventario;
GRANT SELECT, INSERT, UPDATE ON dbo.Correccion TO VulnTrack_inventario;
GRANT EXECUTE ON dbo.RevisarMitigacion TO VulnTrack_inventario;
DENY
UPDATE ON dbo.Hallazgo(Estado) TO VulnTrack_inventario;
END;
GO

CREATE
OR ALTER
TRIGGER dbo.TR_Hallazgo_EstadoInicial ON dbo.Hallazgo AFTER INSERT AS
BEGIN
 IF
EXISTS(SELECT 1 FROM inserted WHERE Estado<>'NO_MITIGADO') THROW 51020,'Un hallazgo nuevo debe iniciar NO MITIGADO.',1;
END;
GO
