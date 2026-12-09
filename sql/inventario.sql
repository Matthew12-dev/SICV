USE
[VULNTRACK];
GO
IF OBJECT_ID(N'dbo.Inventario', N'U') IS NULL
BEGIN
CREATE TABLE dbo.Inventario
(
    Id          BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_Inventario PRIMARY KEY,
    Hostname    NVARCHAR(255) NOT NULL,
    DireccionIp VARCHAR(15) NOT NULL,
    Tipo        VARCHAR(20) NOT NULL,
    Responsable NVARCHAR(200) NOT NULL,
    AreaId      NVARCHAR(50) NOT NULL CONSTRAINT DF_Inventario_AreaId DEFAULT N'',
    CONSTRAINT UQ_Inventario_DireccionIp_AreaId UNIQUE (DireccionIp, AreaId),
    CONSTRAINT CK_Inventario_Tipo CHECK (Tipo IN ('SERVIDOR', 'COMPUTADORA', 'ROUTER', 'SWITCH'))
);
END;
GO

-- Actualiza los tipos permitidos también en instalaciones existentes.
SET XACT_ABORT ON;
BEGIN
TRANSACTION;
IF
OBJECT_ID(N'dbo.CK_Inventario_Tipo', N'C') IS NOT NULL
ALTER TABLE dbo.Inventario DROP CONSTRAINT CK_Inventario_Tipo;
ALTER TABLE dbo.Inventario WITH CHECK ADD CONSTRAINT CK_Inventario_Tipo
    CHECK (Tipo IN ('SERVIDOR','COMPUTADORA','ROUTER','SWITCH',
    'ACCESS_POINT','IMPRESORA','VIDEOCAMARA','TELEFONO','DISPOSITIVO_IOT','UPS'));
COMMIT TRANSACTION;
GO

-- Migración aditiva: conserva los activos existentes.
IF COL_LENGTH('dbo.Inventario', 'DireccionMac') IS NULL
ALTER TABLE dbo.Inventario
    ADD DireccionMac VARCHAR(17) NOT NULL CONSTRAINT DF_Inventario_Mac DEFAULT '';
IF
COL_LENGTH('dbo.Inventario', 'Serial') IS NULL
ALTER TABLE dbo.Inventario
    ADD Serial NVARCHAR(100) NOT NULL CONSTRAINT DF_Inventario_Serial DEFAULT '';
IF
COL_LENGTH('dbo.Inventario', 'Area') IS NULL
ALTER TABLE dbo.Inventario
    ADD Area NVARCHAR(150) NOT NULL CONSTRAINT DF_Inventario_Area DEFAULT '';
IF
COL_LENGTH('dbo.Inventario', 'AreaId') IS NULL
ALTER TABLE dbo.Inventario
    ADD AreaId NVARCHAR(50) NOT NULL CONSTRAINT DF_Inventario_AreaId DEFAULT '';
GO

-- Permisos CRUD limitados a esta tabla para el usuario local de la aplicación.
IF DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NOT NULL
    GRANT
SELECT,
INSERT
,
UPDATE,
DELETE
ON OBJECT::dbo.Inventario TO VulnTrack_inventario;
GO
