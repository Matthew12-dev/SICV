:on error exit
-- Instalar con un administrador de SQL Server desde la raíz del proyecto.
-- Crear primero el login SQL VulnTrack_inventario con una contraseña propia.
-- Ejemplo: sqlcmd -S <instancia> -E -C -b -f 65001 -i sql/instalar.sql
-- Para actualizar la iteración 5, usa VULNTRACK_ITERACION5 aquí y en la URL JDBC.
:setvar DatabaseName "VULNTRACK_ITERACION6"
-- Ejecutar desde la raíz del repositorio. En SSMS, habilitar modo SQLCMD
-- y usar rutas absolutas en las instrucciones :r si el directorio es distinto.
:r sql/instalacion/00_base-datos.sql
:r sql/instalacion/01_tablas.sql
:r sql/instalacion/02_cuentas-prueba.sql
:r sql/instalacion/03_seguridad.sql
:r sql/instalacion/04_usuario-permisos.sql
:r sql/instalacion/05_verificar.sql
