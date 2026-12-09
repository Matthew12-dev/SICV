USE
[VULNTRACK];
GO
IF OBJECT_ID(N'dbo.Software', N'U') IS NULL
BEGIN
CREATE TABLE dbo.Software
(
    SwId     BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_Software PRIMARY KEY,
    ActivoId BIGINT NOT NULL,
    Tipo     NVARCHAR(100) NOT NULL CONSTRAINT DF_Software_TipoHistorico DEFAULT '',
    Nombre   NVARCHAR(255) NOT NULL,
    Version  NVARCHAR(100) NOT NULL,
    Estado   NVARCHAR(100) NOT NULL,
    CONSTRAINT FK_Software_Inventario FOREIGN KEY (ActivoId) REFERENCES dbo.Inventario (Id)
);
CREATE INDEX IX_Software_ActivoId ON dbo.Software (ActivoId);
END;
GO
IF DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NOT NULL
    GRANT
SELECT,
INSERT
,
UPDATE,
DELETE
ON OBJECT::dbo.Software TO VulnTrack_inventario;
GO

-- Clasificación unificada. OTRO conserva los registros sin clasificación previa.
IF COL_LENGTH('dbo.Software', 'Categoria') IS NULL
ALTER TABLE dbo.Software
    ADD Categoria VARCHAR(32) NOT NULL
    CONSTRAINT DF_Software_Categoria DEFAULT 'OTRO';
GO
SET XACT_ABORT ON;
BEGIN
TRANSACTION;
IF
EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID(N'dbo.Software') AND name=N'IX_Software_ActivoCategoria')
DROP INDEX IX_Software_ActivoCategoria ON dbo.Software;
IF
OBJECT_ID(N'dbo.CK_Software_Categoria', N'C') IS NOT NULL
ALTER TABLE dbo.Software DROP CONSTRAINT CK_Software_Categoria;
IF
OBJECT_ID(N'dbo.DF_Software_Categoria', N'D') IS NOT NULL
ALTER TABLE dbo.Software DROP CONSTRAINT DF_Software_Categoria;
ALTER TABLE dbo.Software ALTER COLUMN Categoria VARCHAR(32) NOT NULL;
UPDATE dbo.Software
SET Categoria='OTRO'
WHERE Categoria = 'SOFTWARE';
ALTER TABLE dbo.Software
    ADD CONSTRAINT DF_Software_Categoria DEFAULT 'OTRO' FOR Categoria;
ALTER TABLE dbo.Software WITH CHECK ADD CONSTRAINT CK_Software_Categoria
    CHECK (Categoria IN ('OS','FIRMWARE','APLICACION','CONTROLADOR','ANTIVIRUS','UTILIDAD','OTRO'));
CREATE INDEX IX_Software_ActivoCategoria ON dbo.Software (ActivoId, Categoria);
COMMIT TRANSACTION;
GO

-- El campo histórico no es necesario al cargar nuevas instalaciones.
IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id=OBJECT_ID(N'dbo.Software')
           AND name=N'Tipo' AND default_object_id=0)
ALTER TABLE dbo.Software
    ADD CONSTRAINT DF_Software_TipoHistorico DEFAULT '' FOR Tipo;
GO
