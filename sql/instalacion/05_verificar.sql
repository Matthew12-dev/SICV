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
-- Verificación de los objetos mínimos necesarios, sin modificar datos.
IF (SELECT COUNT(*) FROM sys.tables WHERE schema_id=SCHEMA_ID('dbo') AND name IN
 ('Inventario','Software','Vulnerabilidad','Hallazgo','Cuenta','CuentaArea','Auditoria','Ticket','InformeMitigacion','EvidenciaTicket','HistorialTicket','Correccion'))<>12
 THROW 51101, 'Faltan tablas de la aplicación.', 1;
IF COL_LENGTH('dbo.Vulnerabilidad','CvssConsultaUtc') IS NULL OR COL_LENGTH('dbo.Software','Categoria') IS NULL
 OR COL_LENGTH('dbo.Hallazgo','Observaciones') IS NULL
 THROW 51102, 'El esquema no corresponde a la versión actual.', 1;
IF OBJECT_ID('dbo.RevisarMitigacion','P') IS NULL OR OBJECT_ID('dbo.TR_Hallazgo_EstadoInicial','TR') IS NULL
 THROW 51103, 'Faltan reglas de mitigación.', 1;
IF NOT EXISTS(SELECT 1 FROM sys.security_policies WHERE name='PoliticaInventario' AND is_enabled=1)
 THROW 51104, 'El filtro de acceso a Inventario no está activo.', 1;
IF EXISTS(SELECT 1 FROM sys.foreign_keys WHERE is_disabled=1 OR is_not_trusted=1)
 THROW 51105, 'Hay relaciones deshabilitadas o sin validar.', 1;
IF EXISTS(SELECT 1 FROM sys.check_constraints WHERE is_disabled=1 OR is_not_trusted=1)
 THROW 51106, 'Hay restricciones deshabilitadas o sin validar.', 1;
PRINT 'Instalación verificada: 12 tablas y reglas de seguridad disponibles.';
SELECT name AS Tabla FROM sys.tables WHERE schema_id=SCHEMA_ID('dbo') ORDER BY name;
GO
