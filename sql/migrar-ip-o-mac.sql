-- Ejecutar en la base VulnTrack; conserva los registros existentes.
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
SET QUOTED_IDENTIFIER ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID(N'dbo.UQ_Inventario_DireccionIp', N'UQ') IS NOT NULL
        ALTER TABLE dbo.Inventario DROP CONSTRAINT UQ_Inventario_DireccionIp;

    IF OBJECT_ID(N'dbo.UQ_Inventario_DireccionIp_AreaId', N'UQ') IS NOT NULL
        ALTER TABLE dbo.Inventario DROP CONSTRAINT UQ_Inventario_DireccionIp_AreaId;

    IF COLUMNPROPERTY(OBJECT_ID(N'dbo.Inventario'), N'DireccionIp', 'AllowsNull') = 0
        ALTER TABLE dbo.Inventario ALTER COLUMN DireccionIp VARCHAR(15) NULL;

    IF OBJECT_ID(N'dbo.DF_Inventario_Mac', N'D') IS NOT NULL
        ALTER TABLE dbo.Inventario DROP CONSTRAINT DF_Inventario_Mac;

    IF COLUMNPROPERTY(OBJECT_ID(N'dbo.Inventario'), N'DireccionMac', 'AllowsNull') = 0
        ALTER TABLE dbo.Inventario ALTER COLUMN DireccionMac VARCHAR(17) NULL;

    IF OBJECT_ID(N'dbo.CK_Inventario_IpOMac', N'C') IS NULL
        ALTER TABLE dbo.Inventario WITH CHECK ADD CONSTRAINT CK_Inventario_IpOMac
            CHECK (
                NULLIF(TRIM(CHAR(9) + CHAR(10) + CHAR(11) + CHAR(12) + CHAR(13) + ' ' FROM DireccionIp), '') IS NOT NULL
                OR NULLIF(TRIM(CHAR(9) + CHAR(10) + CHAR(11) + CHAR(12) + CHAR(13) + ' ' FROM DireccionMac), '') IS NOT NULL
            );

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.Inventario')
          AND name = N'UQ_Inventario_DireccionIp_AreaId'
    )
        CREATE UNIQUE INDEX UQ_Inventario_DireccionIp_AreaId ON dbo.Inventario (DireccionIp, AreaId)
            WHERE DireccionIp IS NOT NULL AND DireccionIp <> '';

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
