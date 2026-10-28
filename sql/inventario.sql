USE [DemoTest];
GO
IF OBJECT_ID(N'dbo.Inventario', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Inventario (
        Id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_Inventario PRIMARY KEY,
        Hostname NVARCHAR(255) NOT NULL,
        DireccionIp VARCHAR(15) NOT NULL,
        Tipo VARCHAR(20) NOT NULL,
        Responsable NVARCHAR(200) NOT NULL,
        CONSTRAINT UQ_Inventario_DireccionIp UNIQUE (DireccionIp),
        CONSTRAINT CK_Inventario_Tipo CHECK (Tipo IN ('SERVIDOR','COMPUTADORA','ROUTER','SWITCH'))
    );
END;
GO
