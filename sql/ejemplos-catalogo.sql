:on error exit
:setvar DatabaseName "VULNTRACK"
-- Datos ficticios. Las dependencias se vinculan sólo cuando la instalación indicada existe.
USE [$(DatabaseName)];
GO
SET ANSI_NULLS ON;
SET
QUOTED_IDENTIFIER ON;
SET
ANSI_WARNINGS ON;
SET
ANSI_PADDING ON;
SET
CONCAT_NULL_YIELDS_NULL ON;
SET
ARITHABORT ON;
SET
NUMERIC_ROUNDABORT OFF;
SET
XACT_ABORT ON;
SET
NOCOUNT ON;
BEGIN
TRANSACTION;

DECLARE
@cuenta BIGINT = (SELECT TOP (1) Id FROM dbo.Cuenta WHERE Activa = 1 AND Rol = 'TECNICO' ORDER BY Id);
IF
@cuenta IS NULL THROW 51110, 'Se requiere una cuenta técnica activa para vincular los ejemplos.', 1;
EXEC sys.sp_set_session_context @key=N'CuentaId', @value=@cuenta;

DECLARE
@ejemplos TABLE (Grupo INT, Categoria VARCHAR(15), Nombre NVARCHAR(255), Area NVARCHAR(150),
    Responsable NVARCHAR(200), Criticidad VARCHAR(20), ActivoId BIGINT, PRIMARY KEY (Grupo, Categoria));
INSERT
@ejemplos(Grupo, Categoria, Nombre, Area, Responsable, Criticidad) VALUES
    (1,'SERVICIO',N'Portal interno de aplicaciones',N'Tecnología de la Información',N'Lucía Rivas', 'ALTA'),
    (1,'PERSONA',N'Lucía Rivas',N'Tecnología de la Información',N'Coordinación de plataformas', 'MEDIA'),
    (1,'INFORMACION',N'Registro de solicitudes internas',N'Tecnología de la Información',N'Lucía Rivas', 'ALTA'),
    (2,'SERVICIO',N'Videovigilancia de sede',N'Seguridad Física',N'Mateo Salas', 'ALTA'),
    (2,'PERSONA',N'Mateo Salas',N'Seguridad Física',N'Coordinación de seguridad', 'MEDIA'),
    (2,'INFORMACION',N'Registro de imágenes de videovigilancia',N'Seguridad Física',N'Mateo Salas', 'ALTA'),
    (3,'SERVICIO',N'Publicación web de validación',N'Tecnología de la Información',N'Elena Torres', 'MEDIA'),
    (3,'PERSONA',N'Elena Torres',N'Tecnología de la Información',N'Coordinación de aplicaciones', 'MEDIA'),
    (3,'INFORMACION',N'Contenido web de validación',N'Tecnología de la Información',N'Elena Torres', 'MEDIA');

DECLARE
@areas TABLE (Nombre NVARCHAR(150) PRIMARY KEY, AreaId NVARCHAR(50));
INSERT
@areas
SELECT e.Area, COALESCE(a.AreaId, dbo.CodigoArea(N'', e.Area))
FROM (SELECT DISTINCT Area FROM @ejemplos) e OUTER APPLY (SELECT MIN(x.AreaId) AS AreaId FROM dbo.Area x WHERE x.NombreArea=e.Area HAVING COUNT(*)=1) a;
INSERT
dbo.Area(AreaId, NombreArea, CuentaId)
SELECT x.AreaId, x.Nombre, @cuenta
FROM @areas x
WHERE NOT EXISTS (SELECT 1 FROM dbo.Area a WITH (UPDLOCK, HOLDLOCK) WHERE a.AreaId = x.AreaId);

INSERT
dbo.ActivoEmpresa(Categoria, Nombre, Area, AreaId, Responsable, Criticidad)
SELECT e.Categoria, e.Nombre, e.Area, x.AreaId, e.Responsable, e.Criticidad
FROM @ejemplos e
         JOIN @areas x ON x.Nombre = e.Area
WHERE NOT EXISTS (SELECT 1
                  FROM dbo.ActivoEmpresa a WITH (UPDLOCK, HOLDLOCK)
    WHERE a.Categoria = e.Categoria AND a.Nombre = e.Nombre AND a.Area = e.Area);

UPDATE e
SET ActivoId = a.Id FROM @ejemplos e
CROSS APPLY (SELECT MIN(Id) Id FROM dbo.ActivoEmpresa a
    WHERE a.Categoria=e.Categoria AND a.Nombre=e.Nombre AND a.Area=e.Area) a;

INSERT
dbo.ActivoInformacion(ActivoId, Confidencialidad, Ubicacion)
SELECT e.ActivoId,
       CASE e.Grupo WHEN 2 THEN 'RESTRINGIDA' ELSE 'INTERNA' END,
       CASE e.Grupo
           WHEN 1 THEN N'Repositorio del portal interno'
           WHEN 2 THEN N'Almacenamiento de seguridad'
           ELSE N'Repositorio de validación' END
FROM @ejemplos e
WHERE e.Categoria = 'INFORMACION'
  AND NOT EXISTS (SELECT 1 FROM dbo.ActivoInformacion i WHERE i.ActivoId = e.ActivoId);

INSERT
dbo.ActivoPersona(ActivoId, Funcion, Contacto)
SELECT e.ActivoId,
       CASE e.Grupo
           WHEN 1 THEN N'Administración de plataformas'
           WHEN 2 THEN N'Operación de seguridad'
           ELSE N'Coordinación de aplicaciones' END,
       CASE e.Grupo
           WHEN 1 THEN N'lucia.rivas@example.invalid'
           WHEN 2 THEN N'mateo.salas@example.invalid'
           ELSE N'elena.torres@example.invalid' END
FROM @ejemplos e
WHERE e.Categoria = 'PERSONA'
  AND NOT EXISTS (SELECT 1 FROM dbo.ActivoPersona p WHERE p.ActivoId = e.ActivoId);

INSERT
dbo.ActivoServicio(ActivoId, Modalidad, Referencia)
SELECT e.ActivoId, 'INTERNO', CONCAT(N'Escenario ficticio del catálogo · ', e.Grupo)
FROM @ejemplos e
WHERE e.Categoria = 'SERVICIO'
  AND NOT EXISTS (SELECT 1 FROM dbo.ActivoServicio s WHERE s.ActivoId = e.ActivoId);

DECLARE
@instalaciones TABLE (ServicioId BIGINT, SwId BIGINT, ProductoId BIGINT, EquipoId BIGINT,
    PRIMARY KEY(ServicioId, SwId));
INSERT
@instalaciones
SELECT e.ActivoId, s.SwId, s.ActivoSoftwareId, a.Id
FROM @ejemplos e
         JOIN dbo.Inventario i ON
    (e.Grupo = 1 AND i.Hostname IN (N'LIM-APP-PRD01', N'LIM-DB-PRD01')) OR
    (e.Grupo = 2 AND i.Hostname = N'Videocamara 1') OR (e.Grupo = 3 AND i.Hostname = N'PC 2')
         JOIN dbo.Software s ON s.ActivoId = i.Id
         JOIN dbo.ActivoEmpresa a ON a.EquipoId = i.Id
WHERE e.Categoria = 'SERVICIO'
  AND (
    (e.Grupo = 1 AND s.Nombre IN (N'Nginx', N'PostgreSQL')) OR (e.Grupo = 2 AND s.Nombre = N'HyperVision') OR
    (e.Grupo = 3 AND s.Nombre IN (N'Apache', N'PHP'))
    );

INSERT
dbo.ServicioInstalacion(ServicioId, SwId)
SELECT s.ServicioId, s.SwId
FROM @instalaciones s
WHERE NOT EXISTS (SELECT 1 FROM dbo.ServicioInstalacion si WHERE si.ServicioId = s.ServicioId AND si.SwId = s.SwId);

WITH Relaciones AS (SELECT s.ActivoId  OrigenId,
                           s.Categoria OrigenCategoria,
                           i.ActivoId  DestinoId,
                           i.Categoria DestinoCategoria,
                           'PROCESA'   Tipo
                    FROM @ejemplos s
                             JOIN @ejemplos i ON i.Grupo = s.Grupo
                    WHERE s.Categoria = 'SERVICIO'
                      AND i.Categoria = 'INFORMACION'
                    UNION
                    SELECT p.ActivoId, p.Categoria, s.ActivoId, s.Categoria, 'RESPONSABLE_DE'
                    FROM @ejemplos p
                             JOIN @ejemplos s ON s.Grupo = p.Grupo
                    WHERE p.Categoria = 'PERSONA'
                      AND s.Categoria = 'SERVICIO'
                    UNION
                    SELECT ServicioId, 'SERVICIO', ProductoId, 'SOFTWARE', 'DEPENDE_DE'
                    FROM @instalaciones
                    WHERE ProductoId IS NOT NULL
                    UNION
                    SELECT ServicioId, 'SERVICIO', EquipoId, 'HARDWARE', 'DEPENDE_DE'
                    FROM @instalaciones)
INSERT
dbo.ActivoRelacion(OrigenId, OrigenCategoria, DestinoId, DestinoCategoria, Tipo)
SELECT OrigenId, OrigenCategoria, DestinoId, DestinoCategoria, Tipo
FROM Relaciones r
WHERE NOT EXISTS (SELECT 1
                  FROM dbo.ActivoRelacion x
                  WHERE x.OrigenId = r.OrigenId AND x.DestinoId = r.DestinoId AND x.Tipo = r.Tipo);

COMMIT TRANSACTION;
SELECT Categoria, COUNT(*) AS Activos
FROM dbo.vActivoEmpresaVisible
GROUP BY Categoria
ORDER BY Categoria;
SELECT COUNT(*) AS InstalacionesVinculadas
FROM dbo.ServicioInstalacion;
GO
