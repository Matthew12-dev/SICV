-- Ejecutar en modo SQLCMD. La migración conserva los identificadores de las tablas originales.
USE [$(DatabaseName)];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_WARNINGS ON;
SET ANSI_PADDING ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET ARITHABORT ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.ActivoEmpresa', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.ActivoEmpresa (
        Id BIGINT IDENTITY PRIMARY KEY,
        Categoria VARCHAR(15) NOT NULL,
        Nombre NVARCHAR(255) NOT NULL,
        Area NVARCHAR(150) NOT NULL DEFAULT N'',
        Responsable NVARCHAR(200) NOT NULL DEFAULT N'',
        Estado VARCHAR(15) NOT NULL DEFAULT 'ACTIVO',
        Criticidad VARCHAR(20) NOT NULL DEFAULT 'SIN_CLASIFICAR',
        EquipoId BIGINT NULL REFERENCES dbo.Inventario(Id) ON DELETE CASCADE,
        CONSTRAINT UQ_ActivoEmpresa_IdCategoria UNIQUE (Id, Categoria),
        CONSTRAINT CK_ActivoEmpresa_Categoria CHECK (Categoria IN ('INFORMACION','HARDWARE','SOFTWARE','PERSONA','SERVICIO')),
        CONSTRAINT CK_ActivoEmpresa_Equipo CHECK ((Categoria = 'HARDWARE' AND EquipoId IS NOT NULL)
            OR (Categoria <> 'HARDWARE' AND EquipoId IS NULL)),
        CONSTRAINT CK_ActivoEmpresa_Estado CHECK (Estado IN ('ACTIVO','RETIRADO')),
        CONSTRAINT CK_ActivoEmpresa_Criticidad CHECK (Criticidad IN ('SIN_CLASIFICAR','BAJA','MEDIA','ALTA','CRITICA'))
    );
    CREATE UNIQUE INDEX UQ_ActivoEmpresa_Equipo ON dbo.ActivoEmpresa(EquipoId) WHERE EquipoId IS NOT NULL;
    CREATE INDEX IX_ActivoEmpresa_CategoriaNombre ON dbo.ActivoEmpresa(Categoria, Nombre);

    CREATE TABLE dbo.ActivoInformacion (
        ActivoId BIGINT PRIMARY KEY,
        Categoria VARCHAR(15) NOT NULL DEFAULT 'INFORMACION' CHECK (Categoria = 'INFORMACION'),
        Confidencialidad VARCHAR(15) NOT NULL CHECK (Confidencialidad IN ('PUBLICA','INTERNA','CONFIDENCIAL','RESTRINGIDA')),
        Ubicacion NVARCHAR(255) NOT NULL DEFAULT N'',
        FOREIGN KEY (ActivoId, Categoria) REFERENCES dbo.ActivoEmpresa(Id, Categoria)
    );
    CREATE TABLE dbo.ActivoPersona (
        ActivoId BIGINT PRIMARY KEY,
        Categoria VARCHAR(15) NOT NULL DEFAULT 'PERSONA' CHECK (Categoria = 'PERSONA'),
        Funcion NVARCHAR(150) NOT NULL,
        Contacto NVARCHAR(200) NOT NULL DEFAULT N'',
        CuentaId BIGINT NULL REFERENCES dbo.Cuenta(Id),
        FOREIGN KEY (ActivoId, Categoria) REFERENCES dbo.ActivoEmpresa(Id, Categoria)
    );
    CREATE UNIQUE INDEX UQ_ActivoPersona_Cuenta ON dbo.ActivoPersona(CuentaId) WHERE CuentaId IS NOT NULL;

    CREATE TABLE dbo.ActivoServicio (
        ActivoId BIGINT PRIMARY KEY,
        Categoria VARCHAR(15) NOT NULL DEFAULT 'SERVICIO' CHECK (Categoria = 'SERVICIO'),
        Modalidad VARCHAR(10) NOT NULL CHECK (Modalidad IN ('INTERNO','EXTERNO')),
        Proveedor NVARCHAR(150) NOT NULL DEFAULT N'',
        Referencia NVARCHAR(255) NOT NULL DEFAULT N'',
        FOREIGN KEY (ActivoId, Categoria) REFERENCES dbo.ActivoEmpresa(Id, Categoria)
    );
    CREATE TABLE dbo.ActivoSoftware (
        ActivoId BIGINT PRIMARY KEY,
        Categoria VARCHAR(15) NOT NULL DEFAULT 'SOFTWARE' CHECK (Categoria = 'SOFTWARE'),
        NombreProducto NVARCHAR(255) NOT NULL,
        TipoSoftware VARCHAR(32) NOT NULL CHECK (TipoSoftware IN ('OS','FIRMWARE','APLICACION','CONTROLADOR','ANTIVIRUS','UTILIDAD','OTRO')),
        Fabricante NVARCHAR(150) NOT NULL DEFAULT N'',
        FOREIGN KEY (ActivoId, Categoria) REFERENCES dbo.ActivoEmpresa(Id, Categoria),
        CONSTRAINT UQ_ActivoSoftware_Producto UNIQUE (NombreProducto, TipoSoftware)
    );
    ALTER TABLE dbo.Software ADD ActivoSoftwareId BIGINT NULL
        CONSTRAINT FK_Software_ActivoSoftware REFERENCES dbo.ActivoSoftware(ActivoId);
    CREATE INDEX IX_Software_ActivoSoftware ON dbo.Software(ActivoSoftwareId);

    CREATE TABLE dbo.ActivoRelacion (
        OrigenId BIGINT NOT NULL,
        OrigenCategoria VARCHAR(15) NOT NULL,
        DestinoId BIGINT NOT NULL,
        DestinoCategoria VARCHAR(15) NOT NULL,
        Tipo VARCHAR(20) NOT NULL,
        PRIMARY KEY (OrigenId, DestinoId, Tipo),
        FOREIGN KEY (OrigenId, OrigenCategoria) REFERENCES dbo.ActivoEmpresa(Id, Categoria),
        FOREIGN KEY (DestinoId, DestinoCategoria) REFERENCES dbo.ActivoEmpresa(Id, Categoria),
        CONSTRAINT CK_ActivoRelacion_Tipo CHECK (OrigenId <> DestinoId AND (
            (Tipo = 'DEPENDE_DE' AND OrigenCategoria = 'SERVICIO' AND DestinoCategoria IN ('HARDWARE','SOFTWARE')) OR
            (Tipo = 'PROCESA' AND OrigenCategoria IN ('SERVICIO','SOFTWARE') AND DestinoCategoria = 'INFORMACION') OR
            (Tipo = 'ALMACENA' AND OrigenCategoria IN ('HARDWARE','SOFTWARE') AND DestinoCategoria = 'INFORMACION') OR
            (Tipo = 'RESPONSABLE_DE' AND OrigenCategoria = 'PERSONA' AND DestinoCategoria <> 'PERSONA')
        ))
    );
    CREATE INDEX IX_ActivoRelacion_Destino ON dbo.ActivoRelacion(DestinoId, Tipo, OrigenId);

    -- La dependencia de un servicio se puede precisar hasta la instalación afectada.
    CREATE TABLE dbo.ServicioInstalacion (
        ServicioId BIGINT NOT NULL REFERENCES dbo.ActivoServicio(ActivoId),
        SwId BIGINT NOT NULL REFERENCES dbo.Software(SwId) ON DELETE CASCADE,
        PRIMARY KEY (ServicioId, SwId)
    );
    CREATE INDEX IX_ServicioInstalacion_Software ON dbo.ServicioInstalacion(SwId, ServicioId);
END;
GO

CREATE OR ALTER TRIGGER dbo.TR_Inventario_Catalogo ON dbo.Inventario
WITH EXECUTE AS OWNER
AFTER INSERT, UPDATE AS
BEGIN
    SET NOCOUNT ON;
    INSERT dbo.ActivoEmpresa(Categoria, Nombre, Area, Responsable, EquipoId)
    SELECT 'HARDWARE', i.Hostname, i.Area, i.Responsable, i.Id
    FROM inserted i
    WHERE NOT EXISTS (SELECT 1 FROM dbo.ActivoEmpresa a WHERE a.EquipoId = i.Id);

    UPDATE a SET Nombre = i.Hostname, Area = i.Area, Responsable = i.Responsable
    FROM dbo.ActivoEmpresa a JOIN inserted i ON i.Id = a.EquipoId;
END;
GO

CREATE OR ALTER TRIGGER dbo.TR_Software_Catalogo ON dbo.Software
WITH EXECUTE AS OWNER
AFTER INSERT, UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT (UPDATE(Nombre) OR UPDATE(Categoria)) RETURN;

    DECLARE @productos TABLE (Id BIGINT, Nombre NVARCHAR(255), Tipo VARCHAR(32));
    -- Inserta sólo los productos nuevos y obtiene su Id junto con la clave de origen.
    MERGE dbo.ActivoEmpresa AS catalogo
    USING (
        SELECT DISTINCT TRIM(i.Nombre) AS Nombre, i.Categoria AS Tipo
        FROM inserted i
        WHERE NOT EXISTS (
            SELECT 1 FROM dbo.ActivoSoftware p WITH (UPDLOCK, HOLDLOCK)
            WHERE p.NombreProducto = TRIM(i.Nombre) AND p.TipoSoftware = i.Categoria
        )
    ) AS nuevo ON 1 = 0
    WHEN NOT MATCHED THEN INSERT (Categoria, Nombre) VALUES ('SOFTWARE', nuevo.Nombre)
    OUTPUT inserted.Id, nuevo.Nombre, nuevo.Tipo INTO @productos;

    INSERT dbo.ActivoSoftware(ActivoId, NombreProducto, TipoSoftware)
    SELECT Id, Nombre, Tipo FROM @productos;

    UPDATE s SET ActivoSoftwareId = p.ActivoId
    FROM dbo.Software s JOIN inserted i ON i.SwId = s.SwId
    JOIN dbo.ActivoSoftware p ON p.NombreProducto = TRIM(i.Nombre) AND p.TipoSoftware = i.Categoria
    WHERE s.ActivoSoftwareId IS NULL OR s.ActivoSoftwareId <> p.ActivoId;
END;
GO

CREATE OR ALTER VIEW dbo.vInstalacionCatalogoVisible AS
    SELECT s.SwId, s.ActivoId, s.ActivoSoftwareId, s.Categoria, s.Nombre, s.Version, s.Estado,
           e.Id AS EquipoCatalogoId, i.Hostname AS Equipo
    FROM dbo.Software s JOIN dbo.Inventario i ON i.Id = s.ActivoId
    JOIN dbo.ActivoEmpresa e ON e.EquipoId = i.Id
    JOIN dbo.Cuenta c ON c.Id = TRY_CONVERT(BIGINT, SESSION_CONTEXT(N'CuentaId')) AND c.Activa = 1
    WHERE c.Rol IN ('TECNICO','USUARIO') OR EXISTS (
        SELECT 1 FROM dbo.Hallazgo h JOIN dbo.Ticket t ON t.HallazgoId = h.Id
        WHERE h.SwId = s.SwId AND t.EspecialistaId = c.Id
    );
GO

CREATE OR ALTER VIEW dbo.vActivoEmpresaVisible AS
    WITH Instalaciones AS (
        SELECT SwId, EquipoCatalogoId, ActivoSoftwareId FROM dbo.vInstalacionCatalogoVisible
    ), Componentes AS (
        SELECT EquipoCatalogoId AS Id FROM Instalaciones
        UNION SELECT ActivoSoftwareId FROM Instalaciones
    ), Servicios AS (
        SELECT r.OrigenId AS Id FROM dbo.ActivoRelacion r JOIN Componentes c ON c.Id = r.DestinoId
        WHERE r.Tipo = 'DEPENDE_DE' AND NOT EXISTS (
            SELECT 1 FROM dbo.ServicioInstalacion si WHERE si.ServicioId = r.OrigenId
        )
        UNION SELECT si.ServicioId FROM dbo.ServicioInstalacion si JOIN Instalaciones i ON i.SwId = si.SwId
    ), Alcance AS (
        SELECT Id FROM Componentes UNION SELECT Id FROM Servicios
    ), Contexto AS (
        SELECT r.DestinoId AS Id FROM dbo.ActivoRelacion r JOIN Alcance a ON a.Id = r.OrigenId
        WHERE r.Tipo IN ('PROCESA','ALMACENA')
        UNION SELECT r.OrigenId FROM dbo.ActivoRelacion r JOIN Alcance a ON a.Id = r.DestinoId
        WHERE r.Tipo = 'RESPONSABLE_DE'
    )
    SELECT a.Id, a.Categoria, a.Nombre, a.Area, a.Responsable, a.Estado, a.Criticidad, a.EquipoId
    FROM dbo.ActivoEmpresa a
    JOIN dbo.Cuenta c ON c.Id = TRY_CONVERT(BIGINT, SESSION_CONTEXT(N'CuentaId')) AND c.Activa = 1
    WHERE c.Rol IN ('TECNICO','USUARIO') OR (
        EXISTS (SELECT 1 FROM Alcance x WHERE x.Id = a.Id) OR EXISTS (SELECT 1 FROM Contexto x WHERE x.Id = a.Id)
    );
GO

DECLARE @contexto SQL_VARIANT = SESSION_CONTEXT(N'CuentaId');
DECLARE @cuenta BIGINT = (SELECT TOP (1) Id FROM dbo.Cuenta WHERE Activa = 1 AND Rol IN ('TECNICO','USUARIO')
    ORDER BY CASE WHEN Rol = 'TECNICO' THEN 0 ELSE 1 END, Id);
IF @cuenta IS NULL THROW 51101, 'Se requiere una cuenta activa de inventario para verificar la migración.', 1;
EXEC sys.sp_set_session_context @key = N'CuentaId', @value = @cuenta;

INSERT dbo.ActivoEmpresa(Categoria, Nombre, Area, Responsable, EquipoId)
SELECT 'HARDWARE', i.Hostname, i.Area, i.Responsable, i.Id
FROM dbo.Inventario i WHERE NOT EXISTS (SELECT 1 FROM dbo.ActivoEmpresa a WHERE a.EquipoId = i.Id);

IF COL_LENGTH(N'dbo.Software', N'ProductoDesvinculado') IS NULL
BEGIN
    UPDATE dbo.Software SET Nombre = Nombre WHERE ActivoSoftwareId IS NULL;
    IF EXISTS (SELECT 1 FROM dbo.Software WHERE ActivoSoftwareId IS NULL)
        THROW 51102, 'Quedaron instalaciones sin producto asociado.', 1;
END;
IF EXISTS (SELECT 1 FROM dbo.Inventario i WHERE NOT EXISTS (SELECT 1 FROM dbo.ActivoEmpresa a WHERE a.EquipoId = i.Id))
    THROW 51103, 'Quedaron equipos sin ficha de catálogo.', 1;

IF DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NOT NULL
BEGIN
    GRANT SELECT, INSERT, UPDATE ON dbo.ActivoEmpresa TO VulnTrack_inventario;
    GRANT SELECT, INSERT, UPDATE ON dbo.ActivoInformacion TO VulnTrack_inventario;
    GRANT SELECT, INSERT, UPDATE ON dbo.ActivoPersona TO VulnTrack_inventario;
    GRANT SELECT, INSERT, UPDATE ON dbo.ActivoServicio TO VulnTrack_inventario;
    GRANT SELECT, INSERT, UPDATE ON dbo.ActivoSoftware TO VulnTrack_inventario;
    GRANT SELECT, INSERT, DELETE ON dbo.ActivoRelacion TO VulnTrack_inventario;
    GRANT SELECT, INSERT, DELETE ON dbo.ServicioInstalacion TO VulnTrack_inventario;
    GRANT SELECT ON dbo.vActivoEmpresaVisible TO VulnTrack_inventario;
    GRANT SELECT ON dbo.vInstalacionCatalogoVisible TO VulnTrack_inventario;
    DENY UPDATE ON dbo.Software(ActivoSoftwareId) TO VulnTrack_inventario;
END;

EXEC sys.sp_set_session_context @key = N'CuentaId', @value = @contexto;
COMMIT TRANSACTION;
GO
