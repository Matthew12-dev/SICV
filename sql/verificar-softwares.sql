-- Verificación transaccional: no conserva datos de prueba.
USE VULNTRACK;
GO
SET NOCOUNT ON;
SET XACT_ABORT OFF;
BEGIN TRANSACTION;
BEGIN TRY
    DECLARE @ip VARCHAR(15), @n INT = 1, @activo BIGINT, @otro BIGINT;
    WHILE @n < 255
    BEGIN
        SET @ip = '198.19.253.' + CONVERT(VARCHAR(3), @n);
        IF NOT EXISTS (SELECT 1 FROM dbo.Inventario WHERE DireccionIp=@ip) BREAK;
        SET @n += 1;
    END;
    IF @n = 255 THROW 51000, 'No hay IP libre para la prueba.', 1;
    INSERT dbo.Inventario(Hostname, DireccionIp, Tipo, Responsable)
        VALUES('prueba-software-temporal', @ip, 'SERVIDOR', 'Prueba');
    SET @activo = SCOPE_IDENTITY();
    INSERT dbo.Software(ActivoId, Tipo, Nombre, Version, Estado)
        VALUES(@activo, N'Sistema operativo', N'Sistema de prueba', N'1.0', N'Activo'),
              (@activo, N'Aplicación', N'Aplicación de prueba', N'2.0', N'Pendiente');
    UPDATE dbo.Software SET Categoria='OS' WHERE ActivoId=@activo;
    UPDATE dbo.Software SET Categoria='FIRMWARE' WHERE ActivoId=@activo AND Nombre=N'Aplicación de prueba';
    EXECUTE AS USER='VulnTrack_inventario';
    DECLARE @cantidad INT;
    SELECT @cantidad=COUNT(*) FROM dbo.Software WHERE ActivoId=@activo;
    DECLARE @software INT, @firmware INT;
    SELECT @software=COUNT(*) FROM dbo.Software WHERE ActivoId=@activo AND Categoria='OS';
    SELECT @firmware=COUNT(*) FROM dbo.Software WHERE ActivoId=@activo AND Categoria='FIRMWARE';
    REVERT;
    IF @software <> 1 OR @firmware <> 1 THROW 51004, 'El filtro de categoría no separa las instalaciones.', 1;
    BEGIN TRY
        UPDATE dbo.Software SET Categoria='INVALIDA' WHERE ActivoId=@activo;
        THROW 51005, 'Se permitió una categoría inválida.', 1;
    END TRY
    BEGIN CATCH
        IF ERROR_NUMBER() <> 547 THROW;
    END CATCH;
    IF @cantidad <> 2 THROW 51001, 'La consulta debe devolver dos softwares para el activo.', 1;
    BEGIN TRY
        INSERT dbo.Software(ActivoId, Tipo, Nombre, Version, Estado) VALUES(-1, 'x', 'x', 'x', 'x');
        THROW 51002, 'Se permitió un software sin activo válido.', 1;
    END TRY
    BEGIN CATCH
        IF ERROR_NUMBER() <> 547 THROW;
    END CATCH;
    BEGIN TRY
        DELETE dbo.Inventario WHERE Id=@activo;
        THROW 51003, 'Se permitió eliminar un activo con softwares asociados.', 1;
    END TRY
    BEGIN CATCH
        IF ERROR_NUMBER() <> 547 THROW;
    END CATCH;
    ROLLBACK TRANSACTION;
    PRINT 'OK: relación 1:N, categorías separadas, consulta autorizada y rechazo de huérfanos. Prueba revertida.';
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
