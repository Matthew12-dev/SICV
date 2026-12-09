SET
QUOTED_IDENTIFIER ON;
SET
ANSI_NULLS ON;
SET
ANSI_PADDING ON;
SET
ANSI_WARNINGS ON;
SET
ARITHABORT ON;
SET
CONCAT_NULL_YIELDS_NULL ON;
SET
NUMERIC_ROUNDABORT OFF;
USE
VULNTRACK;
GO
IF OBJECT_ID(N'dbo.Vulnerabilidad',N'U') IS NULL
BEGIN
CREATE TABLE dbo.Vulnerabilidad
(
    Id        BIGINT IDENTITY PRIMARY KEY,
    Cve       VARCHAR(40) NULL,
    Cwe       VARCHAR(20)   NOT NULL,
    Titulo    NVARCHAR(255) NOT NULL,
    Severidad VARCHAR(15)   NOT NULL,
    Score     DECIMAL(3, 1) NOT NULL
        CONSTRAINT CK_Vulnerabilidad_Score CHECK (Score BETWEEN 0 AND 10),
    CONSTRAINT CK_Vulnerabilidad_Severidad CHECK (Severidad IN ('INFORMATIVA', 'BAJA', 'MEDIA', 'ALTA', 'CRITICA'))
);
END;
IF
NOT EXISTS(SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID(N'dbo.Vulnerabilidad') AND name=N'UQ_Vulnerabilidad_Cve')
CREATE UNIQUE INDEX UQ_Vulnerabilidad_Cve ON dbo.Vulnerabilidad (Cve) WHERE Cve IS NOT NULL;
IF
OBJECT_ID(N'dbo.Hallazgo',N'U') IS NULL
BEGIN
CREATE TABLE dbo.Hallazgo
(
    Id               BIGINT IDENTITY PRIMARY KEY,
    SwId             BIGINT      NOT NULL,
    VulnerabilidadId BIGINT      NOT NULL,
    Estado           VARCHAR(15) NOT NULL
        CONSTRAINT CK_Hallazgo_Estado CHECK (Estado IN ('MITIGADO', 'NO_MITIGADO')),
    FechaDeteccion   DATE        NOT NULL,
    CONSTRAINT FK_Hallazgo_Software FOREIGN KEY (SwId) REFERENCES dbo.Software (SwId),
    CONSTRAINT FK_Hallazgo_Vulnerabilidad FOREIGN KEY (VulnerabilidadId) REFERENCES dbo.Vulnerabilidad (Id),
    CONSTRAINT UQ_Hallazgo_SoftwareVulnerabilidad UNIQUE (SwId, VulnerabilidadId)
);
CREATE INDEX IX_Hallazgo_Vulnerabilidad ON dbo.Hallazgo (VulnerabilidadId);
END;
GO
IF DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NOT NULL
BEGIN
 GRANT
SELECT,
INSERT
,
UPDATE,
DELETE
ON OBJECT::dbo.Vulnerabilidad TO VulnTrack_inventario;
GRANT
SELECT,
INSERT
,
UPDATE,
DELETE
ON OBJECT::dbo.Hallazgo TO VulnTrack_inventario;
END;
GO

-- CVSS puede no estar publicado en versión 4.0. NULL no equivale a cero.
ALTER TABLE dbo.Vulnerabilidad ALTER COLUMN Score DECIMAL(3,1) NULL;
ALTER TABLE dbo.Vulnerabilidad ALTER COLUMN Severidad VARCHAR(15) NULL;
IF
COL_LENGTH('dbo.Vulnerabilidad','CvssVersion') IS NULL
ALTER TABLE dbo.Vulnerabilidad
    ADD CvssVersion VARCHAR(10) NULL;
IF
COL_LENGTH('dbo.Vulnerabilidad','CvssVector') IS NULL
ALTER TABLE dbo.Vulnerabilidad
    ADD CvssVector NVARCHAR(2000) NULL;
IF
COL_LENGTH('dbo.Vulnerabilidad','CvssFuente') IS NULL
ALTER TABLE dbo.Vulnerabilidad
    ADD CvssFuente NVARCHAR(255) NULL;
IF
COL_LENGTH('dbo.Vulnerabilidad','CvssTipo') IS NULL
ALTER TABLE dbo.Vulnerabilidad
    ADD CvssTipo VARCHAR(20) NULL;
IF
COL_LENGTH('dbo.Vulnerabilidad','CvssConsultaUtc') IS NULL
ALTER TABLE dbo.Vulnerabilidad
    ADD CvssConsultaUtc DATETIME2(3) NULL;
GO
