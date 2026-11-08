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
-- Esquema final de la aplicación: 12 tablas, sin datos de inventario.
-- Para actualizar versiones antiguas, usar las migraciones originales de sql/.
BEGIN TRANSACTION;
IF OBJECT_ID(N'dbo.Inventario', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Inventario (
        Id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_Inventario PRIMARY KEY,
        Hostname NVARCHAR(255) NOT NULL,
        DireccionIp VARCHAR(15) NOT NULL,
        Tipo VARCHAR(20) NOT NULL,
        Responsable NVARCHAR(200) NOT NULL,
        DireccionMac VARCHAR(17) NOT NULL CONSTRAINT DF_Inventario_Mac DEFAULT '',
        Serial NVARCHAR(100) NOT NULL CONSTRAINT DF_Inventario_Serial DEFAULT '',
        Area NVARCHAR(150) NOT NULL CONSTRAINT DF_Inventario_Area DEFAULT '',
        AreaId NVARCHAR(50) NOT NULL CONSTRAINT DF_Inventario_AreaId DEFAULT '',
        CONSTRAINT UQ_Inventario_DireccionIp UNIQUE (DireccionIp),
        CONSTRAINT CK_Inventario_Tipo CHECK (Tipo IN ('SERVIDOR','COMPUTADORA','ROUTER','SWITCH','ACCESS_POINT','IMPRESORA','VIDEOCAMARA','TELEFONO','DISPOSITIVO_IOT','UPS'))
    );
END;
GO
IF OBJECT_ID(N'dbo.Software', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Software (
        SwId BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_Software PRIMARY KEY,
        ActivoId BIGINT NOT NULL,
        Tipo NVARCHAR(100) NOT NULL CONSTRAINT DF_Software_TipoHistorico DEFAULT '',
        Nombre NVARCHAR(255) NOT NULL,
        Version NVARCHAR(100) NOT NULL,
        Estado NVARCHAR(100) NOT NULL,
        Categoria VARCHAR(32) NOT NULL CONSTRAINT DF_Software_Categoria DEFAULT 'OTRO',
        CONSTRAINT CK_Software_Categoria CHECK(Categoria IN ('OS','FIRMWARE','APLICACION','CONTROLADOR','ANTIVIRUS','UTILIDAD','OTRO')),
        CONSTRAINT FK_Software_Inventario FOREIGN KEY (ActivoId) REFERENCES dbo.Inventario(Id)
    );
    CREATE INDEX IX_Software_ActivoCategoria ON dbo.Software(ActivoId,Categoria);
    CREATE INDEX IX_Software_ActivoId ON dbo.Software(ActivoId);
END;
GO
IF OBJECT_ID(N'dbo.Vulnerabilidad',N'U') IS NULL
BEGIN
 CREATE TABLE dbo.Vulnerabilidad(
  Id BIGINT IDENTITY PRIMARY KEY, Cve VARCHAR(40) NULL, Cwe VARCHAR(20) NOT NULL,
  Titulo NVARCHAR(255) NOT NULL, Severidad VARCHAR(15) NULL,
  Score DECIMAL(3,1) NULL CONSTRAINT CK_Vulnerabilidad_Score CHECK(Score BETWEEN 0 AND 10),
  CvssVersion VARCHAR(10) NULL,
  CvssVector NVARCHAR(2000) NULL,
  CvssFuente NVARCHAR(255) NULL,
  CvssTipo VARCHAR(20) NULL,
  CvssConsultaUtc DATETIME2(3) NULL,
  CONSTRAINT CK_Vulnerabilidad_Severidad CHECK(Severidad IN ('INFORMATIVA','BAJA','MEDIA','ALTA','CRITICA'))
 );
END;
IF NOT EXISTS(SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID(N'dbo.Vulnerabilidad') AND name=N'UQ_Vulnerabilidad_Cve')
 CREATE UNIQUE INDEX UQ_Vulnerabilidad_Cve ON dbo.Vulnerabilidad(Cve) WHERE Cve IS NOT NULL;
IF OBJECT_ID(N'dbo.Hallazgo',N'U') IS NULL
BEGIN
 CREATE TABLE dbo.Hallazgo(
  Id BIGINT IDENTITY PRIMARY KEY, SwId BIGINT NOT NULL, VulnerabilidadId BIGINT NOT NULL,
  Estado VARCHAR(15) NOT NULL CONSTRAINT CK_Hallazgo_Estado CHECK(Estado IN ('MITIGADO','NO_MITIGADO')),
  FechaDeteccion DATE NOT NULL,
  CONSTRAINT FK_Hallazgo_Software FOREIGN KEY(SwId) REFERENCES dbo.Software(SwId),
  CONSTRAINT FK_Hallazgo_Vulnerabilidad FOREIGN KEY(VulnerabilidadId) REFERENCES dbo.Vulnerabilidad(Id),
  CONSTRAINT UQ_Hallazgo_SoftwareVulnerabilidad UNIQUE(SwId,VulnerabilidadId)
 );
 CREATE INDEX IX_Hallazgo_Vulnerabilidad ON dbo.Hallazgo(VulnerabilidadId);
END;
GO
IF OBJECT_ID('dbo.Cuenta','U') IS NULL
 CREATE TABLE dbo.Cuenta(Id BIGINT IDENTITY PRIMARY KEY,Usuario NVARCHAR(80) NOT NULL UNIQUE,Nombre NVARCHAR(150) NOT NULL,Correo NVARCHAR(200) NOT NULL UNIQUE,
 Rol VARCHAR(15) NOT NULL CHECK(Rol IN ('USUARIO','TECNICO','ESPECIALISTA')),PasswordHash VARCHAR(255) NOT NULL,Activa BIT NOT NULL DEFAULT 1,
 AdministraCuentas BIT NOT NULL DEFAULT 0,CambiarClave BIT NOT NULL DEFAULT 0,Especialidad NVARCHAR(150) NOT NULL DEFAULT '',Intentos INT NOT NULL DEFAULT 0,BloqueadoHasta DATETIME2 NULL);
IF OBJECT_ID('dbo.CuentaArea','U') IS NULL
 CREATE TABLE dbo.CuentaArea(CuentaId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),AreaId NVARCHAR(50) NOT NULL,PRIMARY KEY(CuentaId,AreaId));
IF OBJECT_ID('dbo.Auditoria','U') IS NULL
 CREATE TABLE dbo.Auditoria(Id BIGINT IDENTITY PRIMARY KEY,CuentaId BIGINT NULL,Fecha DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),Accion VARCHAR(50) NOT NULL,Entidad VARCHAR(50) NOT NULL,RegistroId BIGINT NOT NULL,Detalle NVARCHAR(2000) NOT NULL);
GO
IF OBJECT_ID('dbo.Ticket','U') IS NULL
BEGIN
 CREATE TABLE dbo.Ticket(Id BIGINT IDENTITY PRIMARY KEY,HallazgoId BIGINT NOT NULL REFERENCES dbo.Hallazgo(Id),TecnicoId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),EspecialistaId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),
  Descripcion NVARCHAR(2000) NOT NULL,Prioridad VARCHAR(15) NOT NULL,FechaObjetivo DATE NOT NULL,
  Estado VARCHAR(30) NOT NULL CHECK(Estado IN('PENDIENTE','EN_ATENCION','PENDIENTE_VALIDACION','CERRADO','RECHAZADO','CANCELADO')),
  CreadoUtc DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME());
 CREATE UNIQUE INDEX UQ_Ticket_Activo ON dbo.Ticket(HallazgoId) WHERE Estado IN('PENDIENTE','EN_ATENCION','PENDIENTE_VALIDACION');
END;
IF OBJECT_ID('dbo.InformeMitigacion','U') IS NULL
 CREATE TABLE dbo.InformeMitigacion(Id BIGINT IDENTITY PRIMARY KEY,TicketId BIGINT NOT NULL REFERENCES dbo.Ticket(Id),EspecialistaId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),
  Accion NVARCHAR(100) NOT NULL,Detalle NVARCHAR(4000) NOT NULL,VersionAnterior NVARCHAR(100) NOT NULL,VersionPosterior NVARCHAR(100) NOT NULL,
  FechaIntervencion DATE NOT NULL,MetodoVerificacion NVARCHAR(2000) NOT NULL,ResultadoVerificacion NVARCHAR(2000) NOT NULL,RiesgoResidual NVARCHAR(2000) NOT NULL,Evidencia NVARCHAR(2000) NOT NULL,
  CreadoUtc DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME());
IF OBJECT_ID('dbo.EvidenciaTicket','U') IS NULL
 CREATE TABLE dbo.EvidenciaTicket(Id BIGINT IDENTITY PRIMARY KEY,InformeId BIGINT NOT NULL REFERENCES dbo.InformeMitigacion(Id),Nombre NVARCHAR(255) NOT NULL,Contenido VARBINARY(MAX) NOT NULL CHECK(DATALENGTH(Contenido)<=5242880));
IF OBJECT_ID('dbo.HistorialTicket','U') IS NULL
 CREATE TABLE dbo.HistorialTicket(Id BIGINT IDENTITY PRIMARY KEY,TicketId BIGINT NOT NULL REFERENCES dbo.Ticket(Id),CuentaId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),FechaUtc DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME(),EstadoAnterior VARCHAR(30) NOT NULL,EstadoNuevo VARCHAR(30) NOT NULL,Comentario NVARCHAR(2000) NOT NULL);
IF OBJECT_ID('dbo.Correccion','U') IS NULL
 CREATE TABLE dbo.Correccion(Id BIGINT IDENTITY PRIMARY KEY,HallazgoId BIGINT NOT NULL REFERENCES dbo.Hallazgo(Id),TecnicoId BIGINT NOT NULL REFERENCES dbo.Cuenta(Id),Propuesta NVARCHAR(2000) NOT NULL,Resolucion NVARCHAR(2000) NULL,RevisorId BIGINT NULL REFERENCES dbo.Cuenta(Id),FechaUtc DATETIME2 NOT NULL DEFAULT SYSUTCDATETIME());
GO
COMMIT TRANSACTION;
GO
