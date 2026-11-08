-- No elimina ni reemplaza una base existente.
USE master;
GO
IF DB_ID(N'$(DatabaseName)') IS NULL
BEGIN
    DECLARE @nombre SYSNAME = N'$(DatabaseName)';
    DECLARE @consulta NVARCHAR(MAX) = N'CREATE DATABASE ' + QUOTENAME(@nombre);
    EXEC sys.sp_executesql @consulta;
END;
GO
