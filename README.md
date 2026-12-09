# VulnTrack 1.0 (SICV)

VulnTrack es una aplicación de escritorio para gestionar activos, software y vulnerabilidades. Permite consultar CVE en la NVD, registrar hallazgos y dar seguimiento a tickets de mitigación. Está desarrollada con Java 21, JavaFX y SQL Server.

## Requisitos

- JDK 21. Configura `JAVA_HOME` con la ruta del JDK y comprueba la versión con `java -version`.
- SQL Server con autenticación SQL y TCP habilitados. Usa `sqlcmd` para la instalación.
- Conexión a Internet para descargar dependencias de Maven por primera vez y consultar la NVD. El proyecto incluye Maven Wrapper.

## Instalación en Windows

### 1. Preparar la base de datos

En SQL Server, crea el inicio de sesión `VulnTrack_inventario` con autenticación de SQL Server y una contraseña propia. Desde la raíz del proyecto, ejecuta el instalador con una cuenta de Windows que tenga permisos administrativos en la instancia.

```powershell
sqlcmd -S 'tcp:127.0.0.1,14330' -E -C -b -f 65001 -i .\sql\instalar.sql
```

Sustituye `127.0.0.1,14330` por el servidor y puerto de tu instancia. El script crea la base `VULNTRACK` y prepara las tablas y los permisos.

### 2. Configurar la conexión

La conexión de demostración se define en la constante `URL` de [DatabaseConfig.java](src/main/java/com/demo/VulnTrack/config/DatabaseConfig.java). Está configurada para `localhost:14330`, la instancia `CIB02SQLSERVER`, la base `VULNTRACK` y el inicio de sesión `VulnTrack_inventario`. Si tu instancia, puerto o contraseña de SQL Server son distintos, ajusta `URL` antes de compilar.

### 3. Compilar y ejecutar

Ejecuta estos comandos en PowerShell desde la raíz del proyecto.

```powershell
.\mvnw.cmd -B package
java -jar .\target\VulnTrack-1.0-ejecutable.jar
```

Inicia sesión con una de las [cuentas de prueba](LOGIN-Y-TICKETS.md#cuentas-de-prueba).

Para abrir el proyecto en IntelliJ IDEA, importa `pom.xml` como proyecto Maven y selecciona JDK 21. También puedes iniciar la aplicación con `.\mvnw.cmd javafx:run` desde la terminal de IntelliJ.

## Documentación

- [Roles y tickets de mitigación](LOGIN-Y-TICKETS.md)
- [Consulta de CVE en la NVD](NVD.md)
- [Licencia MIT](LICENSE)
