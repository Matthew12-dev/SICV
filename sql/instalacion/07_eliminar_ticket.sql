USE [$(DatabaseName)];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO
CREATE OR ALTER PROCEDURE dbo.EliminarTicket
    @CuentaId BIGINT,
    @TicketId BIGINT
WITH EXECUTE AS OWNER
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF @CuentaId IS NULL OR @CuentaId <> ISNULL(TRY_CONVERT(BIGINT, SESSION_CONTEXT(N'CuentaId')), -1)
        THROW 51500, 'La sesión no corresponde al técnico.', 1;

    BEGIN TRY
        BEGIN TRANSACTION;
        IF NOT EXISTS (SELECT 1 FROM dbo.Cuenta WHERE Id=@CuentaId AND Rol='TECNICO' AND Activa=1 AND CambiarClave=0)
            THROW 51500, 'Solo el técnico asignado puede eliminar el ticket.', 1;

        DECLARE @HallazgoId BIGINT, @Estado VARCHAR(30);
        SELECT @HallazgoId=HallazgoId, @Estado=Estado
        FROM dbo.Ticket WITH (XLOCK, HOLDLOCK) WHERE Id=@TicketId AND TecnicoId=@CuentaId;
        IF @HallazgoId IS NULL
            THROW 51501, 'El ticket ya no existe o no está asignado a tu cuenta.', 1;

        DELETE e FROM dbo.EvidenciaTicket e
        JOIN dbo.InformeMitigacion i ON i.Id=e.InformeId WHERE i.TicketId=@TicketId;
        DELETE FROM dbo.InformeMitigacion WHERE TicketId=@TicketId;
        DELETE FROM dbo.HistorialTicket WHERE TicketId=@TicketId;
        DELETE FROM dbo.Ticket WHERE Id=@TicketId;

        INSERT dbo.Auditoria(CuentaId, Accion, Entidad, RegistroId, Detalle)
        VALUES (@CuentaId, 'ELIMINAR', 'Ticket', @TicketId, CONCAT(N'V-ID ', @HallazgoId, N' · Estado ', @Estado));
        COMMIT TRANSACTION;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH;
END;
GO
IF DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NOT NULL
    GRANT EXECUTE ON dbo.EliminarTicket TO VulnTrack_inventario;
GO
