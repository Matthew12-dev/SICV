-- Actualizacion: los permisos de los roles no dependen de las areas.
-- Ejecutar en modo SQLCMD; DatabaseName se define en sql/instalar.sql.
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
SET
XACT_ABORT ON;
GO
USE [VULNTRACK];
GO
-- Procedimiento de validación, filtro por roles/tickets y estado inicial.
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
DECLARE
@equipo NVARCHAR(200) = CASE WHEN OBJECT_ID(N'dbo.TicketEspecialista',N'U') IS NULL
    THEN N'' ELSE N' JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id'
END;
DECLARE
@especialista NVARCHAR(40) = CASE WHEN @equipo=N'' THEN N't.EspecialistaId' ELSE N'x.EspecialistaId'
END;
EXEC(N'CREATE OR ALTER FUNCTION dbo.fnVisibleActivo(@Id BIGINT,@AreaId NVARCHAR(50)) RETURNS TABLE WITH SCHEMABINDING AS RETURN
 SELECT 1 AS Permitido WHERE EXISTS(SELECT 1 FROM dbo.Cuenta c WHERE c.Id=TRY_CONVERT(BIGINT,SESSION_CONTEXT(N''CuentaId'')) AND c.Activa=1 AND
  (c.Rol IN(''USUARIO'',''TECNICO'') OR
  (c.Rol=''ESPECIALISTA'' AND EXISTS(SELECT 1 FROM dbo.Ticket t'+@equipo+N'
   JOIN dbo.Hallazgo h ON h.Id=t.HallazgoId JOIN dbo.Software s ON s.SwId=h.SwId
   WHERE '+@especialista+N'=c.Id AND s.ActivoId=@Id))));');
GO
IF NOT EXISTS(SELECT 1 FROM sys.security_policies WHERE name='PoliticaInventario')
 EXEC('CREATE SECURITY POLICY dbo.PoliticaInventario ADD FILTER PREDICATE dbo.fnVisibleActivo(Id,AreaId) ON dbo.Inventario WITH(STATE=ON)');
COMMIT TRANSACTION;
GO
CREATE
OR ALTER
TRIGGER dbo.TR_Hallazgo_EstadoInicial ON dbo.Hallazgo AFTER INSERT AS
BEGIN
 IF
EXISTS(SELECT 1 FROM inserted WHERE Estado<>'NO_MITIGADO') THROW 51020,'Un hallazgo nuevo debe iniciar NO MITIGADO.',1;
END;
GO
