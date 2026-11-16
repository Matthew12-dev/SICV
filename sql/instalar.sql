:on error exit
:setvar DatabaseName "VULNTRACK_ITERACION5"
-- Ejecutar desde la raíz del repositorio. En SSMS, habilitar modo SQLCMD
-- y usar rutas absolutas en las instrucciones :r si el directorio es distinto.
:r sql/instalacion/00_base-datos.sql
:r sql/instalacion/01_tablas.sql
:r sql/instalacion/02_cuentas-prueba.sql
:r sql/instalacion/03_seguridad.sql
:r sql/instalacion/04_usuario-permisos.sql
:r sql/instalacion/05_verificar.sql
