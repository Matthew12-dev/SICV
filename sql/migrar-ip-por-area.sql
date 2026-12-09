-- Ejecutar en la base VulnTrack con el modelo de catálogo instalado.
SET
XACT_ABORT ON;
BEGIN
TRANSACTION;
GO

CREATE
OR
ALTER FUNCTION dbo.AreaIdInventario(@AreaId NVARCHAR(50), @Area NVARCHAR(150))
    RETURNS NVARCHAR(50)
    AS
BEGIN
    IF
TRIM(@AreaId) = N'' AND TRIM(@Area) <> N''
BEGIN
        DECLARE
@conocida NVARCHAR(50);
SELECT @conocida = MIN(a.AreaId)
FROM dbo.Area a
WHERE a.NombreArea = TRIM(@Area)
  AND a.AreaId <> N''
  AND a.AreaId <> dbo.CodigoArea(N'', a.NombreArea)
HAVING COUNT(*) = 1;
IF
@conocida IS NOT NULL RETURN @conocida;
END;
RETURN dbo.CodigoArea(@AreaId, @Area);
END;
GO

IF OBJECT_ID(N'dbo.UQ_Inventario_DireccionIp', N'UQ') IS NOT NULL
BEGIN
    -- Conserva el Área ID que el catálogo ya muestra para cada equipo.
    DECLARE
@politicaActiva BIT = (
        SELECT is_enabled FROM sys.security_policies
        WHERE object_id = OBJECT_ID(N'dbo.PoliticaInventario')
    );
    IF
@politicaActiva = 1 ALTER
SECURITY POLICY dbo.PoliticaInventario WITH (STATE = OFF);

UPDATE i
SET AreaId = a.AreaId FROM dbo.Inventario i JOIN dbo.ActivoEmpresa a
ON a.EquipoId = i.Id
WHERE i.AreaId <> a.AreaId;

IF
@politicaActiva = 1 ALTER
SECURITY POLICY dbo.PoliticaInventario WITH (STATE = ON);
END;

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.Inventario')
      AND name = N'UQ_Inventario_DireccionIp_AreaId'
)
ALTER TABLE dbo.Inventario
    ADD CONSTRAINT UQ_Inventario_DireccionIp_AreaId UNIQUE (DireccionIp, AreaId);

IF
OBJECT_ID(N'dbo.UQ_Inventario_DireccionIp', N'UQ') IS NOT NULL
ALTER TABLE dbo.Inventario DROP CONSTRAINT UQ_Inventario_DireccionIp;

IF
DATABASE_PRINCIPAL_ID(N'VulnTrack_inventario') IS NOT NULL
    GRANT EXECUTE ON dbo.AreaIdInventario TO VulnTrack_inventario;

COMMIT TRANSACTION;
GO
