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
BEGIN TRANSACTION;
IF EXISTS(SELECT 1 FROM sys.security_policies WHERE name='PoliticaInventario')
 DROP SECURITY POLICY dbo.PoliticaInventario;
GO
CREATE OR ALTER FUNCTION dbo.fnVisibleActivo(@Id BIGINT,@AreaId NVARCHAR(50))
RETURNS TABLE WITH SCHEMABINDING AS
RETURN
    SELECT 1 AS Permitido
    WHERE EXISTS (
        SELECT 1
        FROM dbo.Cuenta AS c
        WHERE c.Id = TRY_CONVERT(BIGINT, SESSION_CONTEXT(N'CuentaId'))
          AND c.Activa = 1
          AND c.CambiarClave = 0
          AND c.Rol IN ('USUARIO','TECNICO','ESPECIALISTA')
    );
GO
IF NOT EXISTS(SELECT 1 FROM sys.security_policies WHERE name='PoliticaInventario')
 EXEC('CREATE SECURITY POLICY dbo.PoliticaInventario ADD FILTER PREDICATE dbo.fnVisibleActivo(Id,AreaId) ON dbo.Inventario WITH(STATE=ON)');
COMMIT TRANSACTION;
GO
CREATE OR ALTER TRIGGER dbo.TR_Hallazgo_EstadoInicial ON dbo.Hallazgo AFTER INSERT AS
BEGIN
 IF EXISTS(SELECT 1 FROM inserted WHERE Estado<>'NO_MITIGADO') THROW 51020,'Un hallazgo nuevo debe iniciar NO MITIGADO.',1;
END;
GO
