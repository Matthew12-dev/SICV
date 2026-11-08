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
-- No cambia contraseñas ni datos si ya están configurados.
IF NOT EXISTS(SELECT 1 FROM dbo.Cuenta WHERE Usuario=N'usuario') INSERT dbo.Cuenta(Usuario,Nombre,Correo,Rol,PasswordHash,AdministraCuentas,Especialidad) VALUES(N'usuario',N'Usuario',N'usuario@vulntrack.test','USUARIO','pbkdf2-sha256$600000$61EeY0sUKykMaUe3yb7lgQ==$WOR44MngISj3cUrmHIXNrzCwMSyugV26S+JJowBTtLw=',0,N'');
IF NOT EXISTS(SELECT 1 FROM dbo.Cuenta WHERE Usuario=N'tecnico') INSERT dbo.Cuenta(Usuario,Nombre,Correo,Rol,PasswordHash,AdministraCuentas,Especialidad) VALUES(N'tecnico',N'Tecnico',N'tecnico@vulntrack.test','TECNICO','pbkdf2-sha256$600000$lIAXaaabCFB5foED7KHAUg==$cfb4NFpkL1JmcpEkgxME42ZZkoFSyJpcrOXVQ68K5LM=',1,N'');
IF NOT EXISTS(SELECT 1 FROM dbo.Cuenta WHERE Usuario=N'especialista') INSERT dbo.Cuenta(Usuario,Nombre,Correo,Rol,PasswordHash,AdministraCuentas,Especialidad) VALUES(N'especialista',N'Especialista',N'especialista@vulntrack.test','ESPECIALISTA','pbkdf2-sha256$600000$cx27Qs5gBK0Qw/0+RDwsCg==$KPEgd9tfsjtD504xpJCwyFNQXlBE/JQ6HZK+pYBl9JQ=',0,N'Mitigación de vulnerabilidades');
GO
-- Los roles no requieren asignaciones de área. Se conservan datos históricos de CuentaArea.


