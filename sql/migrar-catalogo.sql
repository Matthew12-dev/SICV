:on error exit
:setvar DatabaseName "VULNTRACK"
-- Ejecutar desde la raíz del repositorio con una cuenta administradora de la base.
:r sql/instalacion/06_catalogo.sql
:r sql/instalacion/08_modelo_er.sql
:r sql/migrar-ip-por-area.sql
