USE [$(DatabaseName)];
GO
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.Area', N'U') IS NULL
    CREATE TABLE dbo.Area (
        AreaId NVARCHAR(50) NOT NULL CONSTRAINT PK_Area PRIMARY KEY,
        NombreArea NVARCHAR(150) NOT NULL CHECK (LEN(TRIM(NombreArea)) > 0),
        CuentaId BIGINT NULL CONSTRAINT FK_Area_Cuenta REFERENCES dbo.Cuenta(Id)
    );

IF NOT EXISTS (SELECT 1 FROM dbo.Area WHERE AreaId = N'')
    INSERT dbo.Area(AreaId, NombreArea) VALUES (N'', N'Sin área');

IF COL_LENGTH(N'dbo.ActivoEmpresa', N'AreaId') IS NULL
    ALTER TABLE dbo.ActivoEmpresa ADD AreaId NVARCHAR(50) NOT NULL
        CONSTRAINT DF_ActivoEmpresa_AreaId DEFAULT N''
        CONSTRAINT FK_ActivoEmpresa_Area REFERENCES dbo.Area(AreaId);

IF COL_LENGTH(N'dbo.Software', N'ProductoDesvinculado') IS NULL
    ALTER TABLE dbo.Software ADD ProductoDesvinculado BIT NOT NULL
        CONSTRAINT DF_Software_ProductoDesvinculado DEFAULT 0,
        CONSTRAINT CK_Software_ProductoDesvinculado CHECK (ProductoDesvinculado=0 OR ActivoSoftwareId IS NULL);

IF OBJECT_ID(N'dbo.TicketEspecialista', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.TicketEspecialista (
        TicketId BIGINT NOT NULL REFERENCES dbo.Ticket(Id) ON DELETE CASCADE,
        EspecialistaId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),
        CONSTRAINT PK_TicketEspecialista PRIMARY KEY (TicketId, EspecialistaId)
    );
    CREATE INDEX IX_TicketEspecialista_Cuenta ON dbo.TicketEspecialista(EspecialistaId, TicketId);
END;

IF OBJECT_ID(N'dbo.AuditoriaEspecialista', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.AuditoriaEspecialista (
        AuditoriaId BIGINT NOT NULL REFERENCES dbo.Auditoria(Id) ON DELETE CASCADE,
        EspecialistaId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),
        CONSTRAINT PK_AuditoriaEspecialista PRIMARY KEY (AuditoriaId, EspecialistaId)
    );
    CREATE INDEX IX_AuditoriaEspecialista_Cuenta ON dbo.AuditoriaEspecialista(EspecialistaId, AuditoriaId);
END;
GO

CREATE OR ALTER VIEW dbo.Usuario AS
    SELECT Id AS CuentaId, Usuario, Nombre, Activa FROM dbo.Cuenta WHERE Rol = 'USUARIO';
GO
CREATE OR ALTER VIEW dbo.Tecnico AS
    SELECT Id AS CuentaId, Usuario, Nombre, Activa FROM dbo.Cuenta WHERE Rol = 'TECNICO';
GO
CREATE OR ALTER VIEW dbo.Especialista AS
    SELECT Id AS CuentaId, Usuario, Nombre, Activa, Especialidad FROM dbo.Cuenta WHERE Rol = 'ESPECIALISTA';
GO

-- Conserva códigos existentes. Cuando solo existe el nombre, deriva un código estable.
CREATE OR ALTER FUNCTION dbo.CodigoArea(@Codigo NVARCHAR(50), @Nombre NVARCHAR(150))
RETURNS NVARCHAR(50) WITH SCHEMABINDING AS
BEGIN
    RETURN CASE
        WHEN LEN(TRIM(COALESCE(@Codigo, N''))) > 0 THEN TRIM(@Codigo)
        WHEN LEN(TRIM(COALESCE(@Nombre, N''))) > 0
            THEN N'AREA-' + LEFT(CONVERT(NVARCHAR(64), HASHBYTES('SHA2_256', UPPER(TRIM(@Nombre))), 2), 32)
        ELSE N''
    END;
END;
GO

DECLARE @contexto SQL_VARIANT = SESSION_CONTEXT(N'CuentaId');
DECLARE @cuenta BIGINT = (SELECT TOP (1) Id FROM dbo.Cuenta
    WHERE Activa = 1 AND Rol IN ('TECNICO','USUARIO') ORDER BY Id);
IF @cuenta IS NULL THROW 51600, 'Se requiere una cuenta activa para migrar los activos existentes.', 1;
EXEC sys.sp_set_session_context @key = N'CuentaId', @value = @cuenta;

;WITH Legado AS (
    SELECT dbo.CodigoArea(AreaId, Area) AS Codigo, NULLIF(TRIM(Area), N'') AS Nombre FROM dbo.Inventario
    UNION ALL
    SELECT dbo.CodigoArea(N'', Area), NULLIF(TRIM(Area), N'') FROM dbo.ActivoEmpresa
    WHERE Categoria <> 'HARDWARE' AND AreaId = N''
    UNION ALL
    SELECT TRIM(AreaId), NULL FROM dbo.CuentaArea
), Codigos AS (
    SELECT Codigo, COALESCE(MIN(Nombre), Codigo) AS Nombre FROM Legado WHERE Codigo <> N'' GROUP BY Codigo
)
INSERT dbo.Area(AreaId, NombreArea, CuentaId)
SELECT x.Codigo, x.Nombre, historico.CuentaId
FROM Codigos x
OUTER APPLY (
    SELECT CASE WHEN COUNT(DISTINCT CuentaId) = 1 THEN MIN(CuentaId) END AS CuentaId
    FROM dbo.CuentaArea h WHERE TRIM(h.AreaId) = x.Codigo
) historico
WHERE NOT EXISTS (SELECT 1 FROM dbo.Area a WHERE a.AreaId = x.Codigo);

UPDATE a SET AreaId = dbo.CodigoArea(i.AreaId, i.Area)
FROM dbo.ActivoEmpresa a JOIN dbo.Inventario i ON i.Id = a.EquipoId
WHERE a.AreaId = N'' AND dbo.CodigoArea(i.AreaId, i.Area) <> N'';
UPDATE dbo.ActivoEmpresa SET AreaId = dbo.CodigoArea(N'', Area)
WHERE Categoria <> 'HARDWARE' AND AreaId = N'' AND dbo.CodigoArea(N'', Area) <> N'';

-- Si un nombre heredado coincide con un único código conocido, comparte su ficha de área.
DECLARE @equivalencias TABLE (Generado NVARCHAR(50) PRIMARY KEY, Codigo NVARCHAR(50) NOT NULL);
INSERT @equivalencias
SELECT g.AreaId, MIN(a.AreaId)
FROM dbo.Area g JOIN dbo.Area a ON a.NombreArea=g.NombreArea
WHERE g.AreaId=dbo.CodigoArea(N'',g.NombreArea) AND g.CuentaId IS NULL
  AND a.AreaId<>N'' AND a.AreaId<>dbo.CodigoArea(N'',a.NombreArea)
GROUP BY g.AreaId HAVING COUNT(*)=1;
UPDATE a SET AreaId=x.Codigo FROM dbo.ActivoEmpresa a JOIN @equivalencias x ON x.Generado=a.AreaId;
DELETE a FROM dbo.Area a JOIN @equivalencias x ON x.Generado=a.AreaId;

EXEC sys.sp_set_session_context @key = N'CuentaId', @value = @contexto;

INSERT dbo.TicketEspecialista(TicketId, EspecialistaId)
SELECT Id, EspecialistaId FROM dbo.Ticket t
WHERE NOT EXISTS (SELECT 1 FROM dbo.TicketEspecialista x WHERE x.TicketId=t.Id AND x.EspecialistaId=t.EspecialistaId);

INSERT dbo.HistorialTicket(TicketId, CuentaId, EstadoAnterior, EstadoNuevo, Comentario)
SELECT Id, TecnicoId, '', Estado, N'Estado registrado durante la migración.'
FROM dbo.Ticket t WHERE NOT EXISTS (SELECT 1 FROM dbo.HistorialTicket h WHERE h.TicketId=t.Id);

INSERT dbo.AuditoriaEspecialista(AuditoriaId, EspecialistaId)
SELECT a.Id, a.CuentaId FROM dbo.Auditoria a JOIN dbo.Especialista e ON e.CuentaId = a.CuentaId
WHERE NOT (a.Entidad='Cuenta' AND a.Accion='LOGIN_FALLIDO')
  AND NOT EXISTS (SELECT 1 FROM dbo.AuditoriaEspecialista x WHERE x.AuditoriaId=a.Id AND x.EspecialistaId=a.CuentaId);

DELETE x FROM dbo.AuditoriaEspecialista x JOIN dbo.Auditoria a
    ON a.Id=x.AuditoriaId AND a.CuentaId=x.EspecialistaId
WHERE a.Entidad='Cuenta' AND a.Accion='LOGIN_FALLIDO';

-- Conserva cada Id original también como clave única para los consumidores existentes.
DECLARE @Debiles TABLE (Tabla SYSNAME, Propietario SYSNAME);
INSERT @Debiles VALUES (N'Correccion', N'HallazgoId'), (N'HistorialTicket', N'TicketId'), (N'EvidenciaTicket', N'InformeId');
DECLARE @tabla SYSNAME, @propietario SYSNAME, @pk SYSNAME, @ddl NVARCHAR(MAX);
DECLARE claves CURSOR LOCAL FAST_FORWARD FOR SELECT Tabla, Propietario FROM @Debiles;
OPEN claves;
FETCH NEXT FROM claves INTO @tabla, @propietario;
WHILE @@FETCH_STATUS = 0
BEGIN
    SELECT @pk = name FROM sys.key_constraints WHERE parent_object_id=OBJECT_ID(N'dbo.'+@tabla) AND type='PK';
    IF @pk <> N'PK_' + @tabla + N'_Propietario'
    BEGIN
        SET @ddl = N'ALTER TABLE dbo.' + QUOTENAME(@tabla) + N' ADD CONSTRAINT ' + QUOTENAME(N'UQ_'+@tabla+N'_Id')
            + N' UNIQUE NONCLUSTERED (Id); ALTER TABLE dbo.' + QUOTENAME(@tabla) + N' DROP CONSTRAINT ' + QUOTENAME(@pk)
            + N'; ALTER TABLE dbo.' + QUOTENAME(@tabla) + N' ADD CONSTRAINT ' + QUOTENAME(N'PK_'+@tabla+N'_Propietario')
            + N' PRIMARY KEY (' + QUOTENAME(@propietario) + N', Id);';
        EXEC sys.sp_executesql @ddl;
    END;
    FETCH NEXT FROM claves INTO @tabla, @propietario;
END;
CLOSE claves;
DEALLOCATE claves;

-- Una referencia del informe ya es evidencia. Se conserva también como archivo de texto.
INSERT dbo.EvidenciaTicket(InformeId, Nombre, Contenido)
SELECT i.Id, N'referencia.txt', CONVERT(VARBINARY(MAX), CONVERT(VARCHAR(MAX), i.Evidencia COLLATE Latin1_General_100_CI_AS_SC_UTF8))
FROM dbo.InformeMitigacion i
WHERE LEN(TRIM(i.Evidencia)) > 0 AND NOT EXISTS (SELECT 1 FROM dbo.EvidenciaTicket e WHERE e.InformeId = i.Id);
GO

CREATE OR ALTER TRIGGER dbo.TR_Inventario_Catalogo ON dbo.Inventario
WITH EXECUTE AS OWNER
AFTER INSERT, UPDATE AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @registros TABLE (Id BIGINT PRIMARY KEY, AreaId NVARCHAR(50));
    INSERT @registros
    SELECT i.Id, COALESCE(conocida.AreaId,dbo.CodigoArea(i.AreaId,i.Area))
    FROM inserted i
    OUTER APPLY (
        SELECT MIN(a.AreaId) AS AreaId FROM dbo.Area a
        WHERE NULLIF(TRIM(i.AreaId),N'') IS NULL AND a.NombreArea=TRIM(i.Area)
          AND a.AreaId<>N'' AND a.AreaId<>dbo.CodigoArea(N'',a.NombreArea)
        HAVING COUNT(*)=1
    ) conocida;

    DECLARE @areas TABLE (AreaId NVARCHAR(50) PRIMARY KEY, Nombre NVARCHAR(150));
    INSERT @areas
    SELECT r.AreaId, MIN(COALESCE(NULLIF(TRIM(i.Area), N''),r.AreaId))
    FROM inserted i JOIN @registros r ON r.Id=i.Id
    WHERE r.AreaId <> N'' GROUP BY r.AreaId;

    INSERT dbo.Area(AreaId, NombreArea)
    SELECT x.AreaId, x.Nombre FROM @areas x
    WHERE NOT EXISTS (SELECT 1 FROM dbo.Area a WITH (UPDLOCK, HOLDLOCK) WHERE a.AreaId = x.AreaId);

    INSERT dbo.ActivoEmpresa(Categoria, Nombre, Area, AreaId, Responsable, EquipoId)
    SELECT 'HARDWARE', i.Hostname, i.Area, r.AreaId, i.Responsable, i.Id
    FROM inserted i JOIN @registros r ON r.Id=i.Id
    WHERE NOT EXISTS (SELECT 1 FROM dbo.ActivoEmpresa a WHERE a.EquipoId = i.Id);

    UPDATE a SET Nombre = i.Hostname, Area = i.Area, AreaId = r.AreaId, Responsable = i.Responsable
    FROM dbo.ActivoEmpresa a JOIN inserted i ON i.Id=a.EquipoId JOIN @registros r ON r.Id=i.Id;
END;
GO

CREATE OR ALTER TRIGGER dbo.TR_Ticket_Equipo ON dbo.Ticket
WITH EXECUTE AS OWNER
AFTER INSERT, UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF UPDATE(TecnicoId) AND EXISTS (
        SELECT 1 FROM inserted i LEFT JOIN deleted d ON d.Id = i.Id
        WHERE (d.Id IS NULL OR d.TecnicoId <> i.TecnicoId)
          AND NOT EXISTS (SELECT 1 FROM dbo.Tecnico c WHERE c.CuentaId = i.TecnicoId AND c.Activa = 1)
    ) THROW 51601, 'El solicitante debe ser un técnico activo.', 1;

    INSERT dbo.HistorialTicket(TicketId, CuentaId, EstadoAnterior, EstadoNuevo, Comentario)
    SELECT i.Id, i.TecnicoId, '', i.Estado, N'Solicitud creada'
    FROM inserted i WHERE NOT EXISTS (SELECT 1 FROM deleted d WHERE d.Id=i.Id);

    IF UPDATE(EspecialistaId)
    BEGIN
        IF EXISTS (
            SELECT 1 FROM inserted i LEFT JOIN deleted d ON d.Id = i.Id
            WHERE (d.Id IS NULL OR d.EspecialistaId <> i.EspecialistaId)
              AND NOT EXISTS (SELECT 1 FROM dbo.Especialista e WHERE e.CuentaId=i.EspecialistaId AND e.Activa=1)
        ) THROW 51602, 'El responsable debe ser un especialista activo.', 1;

        INSERT dbo.TicketEspecialista(TicketId, EspecialistaId)
        SELECT i.Id, i.EspecialistaId FROM inserted i
        WHERE NOT EXISTS (
            SELECT 1 FROM dbo.TicketEspecialista x WHERE x.TicketId=i.Id AND x.EspecialistaId=i.EspecialistaId
        );

        DELETE x FROM dbo.TicketEspecialista x
        JOIN deleted d ON d.Id=x.TicketId AND d.EspecialistaId=x.EspecialistaId
        JOIN inserted i ON i.Id=d.Id WHERE i.EspecialistaId<>d.EspecialistaId;
    END;

    IF UPDATE(Estado) AND EXISTS (
        SELECT 1 FROM inserted t LEFT JOIN deleted d ON d.Id=t.Id
        WHERE t.Estado = 'PENDIENTE_VALIDACION' AND (d.Estado IS NULL OR d.Estado <> t.Estado)
        AND NOT EXISTS (
            SELECT 1 FROM dbo.EvidenciaTicket e WHERE e.InformeId = (
                SELECT MAX(i.Id) FROM dbo.InformeMitigacion i WHERE i.TicketId=t.Id
            )
        )
    ) THROW 51603, 'El informe de mitigación debe tener evidencia.', 1;
END;
GO

CREATE OR ALTER TRIGGER dbo.TR_Software_Catalogo ON dbo.Software
WITH EXECUTE AS OWNER
AFTER INSERT, UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF NOT (UPDATE(Nombre) OR UPDATE(Categoria)) RETURN;
    DECLARE @productos TABLE (Id BIGINT, Nombre NVARCHAR(255), Tipo VARCHAR(32));

    MERGE dbo.ActivoEmpresa AS catalogo
    USING (
        SELECT DISTINCT TRIM(i.Nombre) AS Nombre, i.Categoria AS Tipo
        FROM inserted i
        WHERE i.ProductoDesvinculado=0 AND NOT EXISTS (
            SELECT 1 FROM dbo.ActivoSoftware p WITH (UPDLOCK, HOLDLOCK)
            WHERE p.NombreProducto=TRIM(i.Nombre) AND p.TipoSoftware=i.Categoria
        )
    ) AS nuevo ON 1=0
    WHEN NOT MATCHED THEN INSERT (Categoria, Nombre) VALUES ('SOFTWARE', nuevo.Nombre)
    OUTPUT inserted.Id, nuevo.Nombre, nuevo.Tipo INTO @productos;

    INSERT dbo.ActivoSoftware(ActivoId, NombreProducto, TipoSoftware)
    SELECT Id, Nombre, Tipo FROM @productos;

    UPDATE s SET ActivoSoftwareId=p.ActivoId
    FROM dbo.Software s JOIN inserted i ON i.SwId=s.SwId
    JOIN dbo.ActivoSoftware p ON p.NombreProducto=TRIM(i.Nombre) AND p.TipoSoftware=i.Categoria
    WHERE i.ProductoDesvinculado=0 AND (s.ActivoSoftwareId IS NULL OR s.ActivoSoftwareId<>p.ActivoId);
END;
GO

CREATE OR ALTER PROCEDURE dbo.VincularProductoInstalacion @SwId BIGINT, @ProductoId BIGINT = NULL
WITH EXECUTE AS OWNER AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @actor BIGINT = TRY_CONVERT(BIGINT, SESSION_CONTEXT(N'CuentaId'));
    IF NOT EXISTS (SELECT 1 FROM dbo.Cuenta WHERE Id=@actor AND Rol='TECNICO' AND Activa=1 AND CambiarClave=0)
        THROW 51607, 'Solo un técnico activo puede cambiar el producto de una instalación.', 1;

    BEGIN TRY
        BEGIN TRANSACTION;
        IF @ProductoId IS NULL
            UPDATE dbo.Software SET ActivoSoftwareId=NULL, ProductoDesvinculado=1 WHERE SwId=@SwId;
        ELSE
            UPDATE s SET ActivoSoftwareId=p.ActivoId, ProductoDesvinculado=0, Nombre=p.NombreProducto, Categoria=p.TipoSoftware
            FROM dbo.Software s JOIN dbo.ActivoSoftware p ON p.ActivoId=@ProductoId WHERE s.SwId=@SwId;
        IF @@ROWCOUNT=0 THROW 51608, 'La instalación o el producto ya no existe.', 1;

        INSERT dbo.Auditoria(CuentaId,Accion,Entidad,RegistroId,Detalle)
        VALUES (@actor,CASE WHEN @ProductoId IS NULL THEN 'DESVINCULAR' ELSE 'VINCULAR' END,
                'Software',@SwId,CASE WHEN @ProductoId IS NULL THEN N'Producto desvinculado' ELSE CONCAT(N'Producto #', @ProductoId) END);
        COMMIT TRANSACTION;
    END TRY
    BEGIN CATCH
        IF XACT_STATE()<>0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER TRIGGER dbo.TR_TicketEspecialista_Equipo ON dbo.TicketEspecialista
WITH EXECUTE AS OWNER
AFTER INSERT, UPDATE, DELETE AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (SELECT 1 FROM inserted i
        WHERE NOT EXISTS (SELECT 1 FROM dbo.Especialista e WHERE e.CuentaId=i.EspecialistaId AND e.Activa=1))
        THROW 51604, 'El equipo de atención solo admite especialistas activos.', 1;

    IF EXISTS (
        SELECT 1 FROM deleted d JOIN dbo.Ticket t ON t.Id=d.TicketId AND t.EspecialistaId=d.EspecialistaId
        WHERE NOT EXISTS (SELECT 1 FROM dbo.TicketEspecialista x WHERE x.TicketId=d.TicketId AND x.EspecialistaId=d.EspecialistaId)
    ) THROW 51605, 'El responsable principal debe permanecer en el equipo de atención.', 1;
END;
GO

CREATE OR ALTER TRIGGER dbo.TR_Auditoria_Especialista ON dbo.Auditoria
WITH EXECUTE AS OWNER
AFTER INSERT AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (SELECT 1 FROM inserted i WHERE i.Entidad='Auditoria'
        AND NOT EXISTS (SELECT 1 FROM dbo.Especialista e WHERE e.CuentaId=i.CuentaId AND e.Activa=1))
        THROW 51609, 'Se requiere un especialista activo para registrar una auditoría.', 1;
    INSERT dbo.AuditoriaEspecialista(AuditoriaId, EspecialistaId)
    SELECT i.Id, e.CuentaId FROM inserted i JOIN dbo.Especialista e ON e.CuentaId=i.CuentaId
    WHERE NOT (i.Entidad='Cuenta' AND i.Accion='LOGIN_FALLIDO');
END;
GO

CREATE OR ALTER TRIGGER dbo.TR_AuditoriaEspecialista_Rol ON dbo.AuditoriaEspecialista
WITH EXECUTE AS OWNER
AFTER INSERT, UPDATE AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (SELECT 1 FROM inserted i
        WHERE NOT EXISTS (SELECT 1 FROM dbo.Especialista e WHERE e.CuentaId=i.EspecialistaId))
        THROW 51606, 'La auditoría solo puede vincular cuentas con rol Especialista.', 1;
END;
GO

DROP SECURITY POLICY IF EXISTS dbo.PoliticaInventario;
GO
CREATE OR ALTER FUNCTION dbo.fnVisibleActivo(@Id BIGINT,@AreaId NVARCHAR(50)) RETURNS TABLE WITH SCHEMABINDING AS RETURN
    SELECT 1 AS Permitido WHERE EXISTS (
        SELECT 1 FROM dbo.Cuenta c WHERE c.Id=TRY_CONVERT(BIGINT,SESSION_CONTEXT(N'CuentaId')) AND c.Activa=1
        AND (c.Rol IN ('USUARIO','TECNICO') OR (c.Rol='ESPECIALISTA' AND EXISTS (
            SELECT 1 FROM dbo.TicketEspecialista x JOIN dbo.Ticket t ON t.Id=x.TicketId
            JOIN dbo.Hallazgo h ON h.Id=t.HallazgoId JOIN dbo.Software s ON s.SwId=h.SwId
            WHERE x.EspecialistaId=c.Id AND s.ActivoId=@Id
        )))
    );
GO
CREATE SECURITY POLICY dbo.PoliticaInventario
    ADD FILTER PREDICATE dbo.fnVisibleActivo(Id,AreaId) ON dbo.Inventario WITH (STATE=ON);
GO

CREATE OR ALTER VIEW dbo.vInstalacionCatalogoVisible AS
    SELECT s.SwId, s.ActivoId, s.ActivoSoftwareId, s.Categoria, s.Nombre, s.Version, s.Estado,
           e.Id AS EquipoCatalogoId, i.Hostname AS Equipo
    FROM dbo.Software s JOIN dbo.Inventario i ON i.Id = s.ActivoId
    JOIN dbo.ActivoEmpresa e ON e.EquipoId = i.Id
    JOIN dbo.Cuenta c ON c.Id = TRY_CONVERT(BIGINT, SESSION_CONTEXT(N'CuentaId')) AND c.Activa = 1
    WHERE c.Rol IN ('TECNICO','USUARIO') OR EXISTS (
        SELECT 1 FROM dbo.Hallazgo h JOIN dbo.Ticket t ON t.HallazgoId = h.Id
        JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id
        WHERE h.SwId = s.SwId AND x.EspecialistaId = c.Id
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
    SELECT a.Id, a.Categoria, a.Nombre, ar.NombreArea AS Area, a.AreaId, a.Responsable, a.Estado, a.Criticidad, a.EquipoId
    FROM dbo.ActivoEmpresa a JOIN dbo.Area ar ON ar.AreaId=a.AreaId
    JOIN dbo.Cuenta c ON c.Id = TRY_CONVERT(BIGINT, SESSION_CONTEXT(N'CuentaId')) AND c.Activa = 1
    WHERE c.Rol IN ('TECNICO','USUARIO') OR (
        EXISTS (SELECT 1 FROM Alcance x WHERE x.Id = a.Id) OR EXISTS (SELECT 1 FROM Contexto x WHERE x.Id = a.Id)
    );
GO

CREATE OR ALTER VIEW dbo.Hardware AS
    SELECT a.Id AS ActivoId, i.Id AS EquipoId, i.Hostname, i.DireccionIp AS IPv4, i.DireccionMac AS MAC
    FROM dbo.ActivoEmpresa a JOIN dbo.Inventario i ON i.Id=a.EquipoId;
GO

CREATE OR ALTER VIEW dbo.Instalacion AS
    SELECT SwId, Version, Estado, EquipoCatalogoId AS HardwareId, ActivoSoftwareId AS SoftwareId
    FROM dbo.vInstalacionCatalogoVisible;
GO

IF DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NOT NULL
BEGIN
    GRANT SELECT, INSERT, UPDATE ON dbo.Area TO VulnTrack_inventario;
    GRANT SELECT ON dbo.Hardware TO VulnTrack_inventario;
    GRANT SELECT ON dbo.Instalacion TO VulnTrack_inventario;
    GRANT SELECT ON dbo.Usuario TO VulnTrack_inventario;
    GRANT SELECT ON dbo.Tecnico TO VulnTrack_inventario;
    GRANT SELECT ON dbo.Especialista TO VulnTrack_inventario;
    GRANT SELECT, INSERT, DELETE ON dbo.TicketEspecialista TO VulnTrack_inventario;
    GRANT SELECT, INSERT ON dbo.AuditoriaEspecialista TO VulnTrack_inventario;
    GRANT EXECUTE ON dbo.VincularProductoInstalacion TO VulnTrack_inventario;
    DENY UPDATE ON dbo.Software(ProductoDesvinculado) TO VulnTrack_inventario;
END;

COMMIT TRANSACTION;
GO
