-- Ejecutar en modo SQLCMD; DatabaseName se define en sql/instalar.sql.
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
GO
USE [$(DatabaseName)];
GO
-- El login de servidor se crea previamente en SSMS con una contraseña elegida por el instalador.
IF SUSER_ID(N'VulnTrack_inventario') IS NULL
    THROW 51100, 'Crea primero el login SQL VulnTrack_inventario. Consulta README.md, Instalación.', 1;
IF DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NULL
    CREATE USER VulnTrack_inventario FOR LOGIN VulnTrack_inventario;
GO
GRANT CONNECT TO VulnTrack_inventario;
GRANT SELECT,INSERT,UPDATE,DELETE ON dbo.Inventario TO VulnTrack_inventario;
GRANT SELECT,INSERT,UPDATE,DELETE ON dbo.Software TO VulnTrack_inventario;
GRANT SELECT,INSERT,UPDATE,DELETE ON dbo.Vulnerabilidad TO VulnTrack_inventario;
GRANT SELECT,INSERT,UPDATE,DELETE ON dbo.Hallazgo TO VulnTrack_inventario;
IF DATABASE_PRINCIPAL_ID('VulnTrack_inventario') IS NOT NULL
BEGIN
 GRANT SELECT,INSERT,UPDATE ON dbo.Cuenta TO VulnTrack_inventario;
 GRANT SELECT,INSERT,UPDATE,DELETE ON dbo.CuentaArea TO VulnTrack_inventario;
 GRANT SELECT,INSERT ON dbo.Auditoria TO VulnTrack_inventario;
 GRANT SELECT,INSERT,UPDATE ON dbo.Ticket TO VulnTrack_inventario;
 GRANT SELECT,INSERT ON dbo.InformeMitigacion TO VulnTrack_inventario;
 GRANT SELECT,INSERT ON dbo.EvidenciaTicket TO VulnTrack_inventario;
 GRANT SELECT,INSERT ON dbo.HistorialTicket TO VulnTrack_inventario;
 GRANT SELECT,INSERT,UPDATE ON dbo.Correccion TO VulnTrack_inventario;
 GRANT EXECUTE ON dbo.RevisarMitigacion TO VulnTrack_inventario;
 DENY UPDATE ON dbo.Hallazgo(Estado) TO VulnTrack_inventario;
END;
GO
