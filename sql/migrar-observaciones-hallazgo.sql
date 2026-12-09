-- Ejecutar en la base VulnTrack con la tabla dbo.Hallazgo instalada.
IF COL_LENGTH(N'dbo.Hallazgo', N'Observaciones') IS NULL
    ALTER TABLE dbo.Hallazgo ADD Observaciones NVARCHAR(2000) NULL;
GO
