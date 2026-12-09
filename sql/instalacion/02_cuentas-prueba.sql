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
-- Datos exclusivamente de la versión interna. Hashes PBKDF2, sin claves reales.
-- Las cuentas internas existentes conservan sus contraseñas y permisos.
DECLARE @CuentasPrueba TABLE (
    Usuario NVARCHAR(80) PRIMARY KEY,
    UsuarioAnterior NVARCHAR(80) NOT NULL,
    Nombre NVARCHAR(150) NOT NULL,
    Correo NVARCHAR(200) NOT NULL,
    Rol VARCHAR(15) NOT NULL,
    PasswordHash VARCHAR(255) NOT NULL,
    AdministraCuentas BIT NOT NULL,
    Especialidad NVARCHAR(150) NOT NULL
);

INSERT @CuentasPrueba
    (Usuario, UsuarioAnterior, Nombre, Correo, Rol, PasswordHash, AdministraCuentas, Especialidad)
VALUES
    (N'fernando.racchumi.v', N'usuario',N'Usuario',N'usuario@vulntrack.test','USUARIO','pbkdf2-sha256$600000$61EeY0sUKykMaUe3yb7lgQ==$WOR44MngISj3cUrmHIXNrzCwMSyugV26S+JJowBTtLw=',0,N''),
    (N'jostin.apaza.v', N'tecnico',N'Tecnico',N'tecnico@vulntrack.test','TECNICO','pbkdf2-sha256$600000$lIAXaaabCFB5foED7KHAUg==$cfb4NFpkL1JmcpEkgxME42ZZkoFSyJpcrOXVQ68K5LM=',1,N''),
    (N'matias.adauto.b', N'especialista',N'Especialista',N'especialista@vulntrack.test','ESPECIALISTA','pbkdf2-sha256$600000$cx27Qs5gBK0Qw/0+RDwsCg==$KPEgd9tfsjtD504xpJCwyFNQXlBE/JQ6HZK+pYBl9JQ=',0,N'Mitigación de vulnerabilidades');

BEGIN TRY
    BEGIN TRANSACTION;

    -- Renombra las cuentas internas ya instaladas conservando su Id.
    UPDATE cuenta SET Usuario = prueba.Usuario
    FROM dbo.Cuenta AS cuenta
    JOIN @CuentasPrueba AS prueba
        ON cuenta.Usuario = prueba.UsuarioAnterior
        AND cuenta.Correo = prueba.Correo
        AND cuenta.Rol = prueba.Rol;

    INSERT dbo.Cuenta (Usuario, Nombre, Correo, Rol, PasswordHash, AdministraCuentas, Especialidad)
    SELECT prueba.Usuario, prueba.Nombre, prueba.Correo, prueba.Rol, prueba.PasswordHash,
        prueba.AdministraCuentas, prueba.Especialidad
    FROM @CuentasPrueba AS prueba
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.Cuenta AS cuenta WITH (UPDLOCK, HOLDLOCK)
        WHERE cuenta.Usuario = prueba.Usuario OR cuenta.Correo = prueba.Correo
    );

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
-- Los roles no requieren asignaciones de área. Se conservan datos históricos de CuentaArea.


