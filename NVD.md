# Consulta NVD en VulnTrack

En Agregar/Editar vulnerabilidad, escribe un CVE y pulsa **Consultar CVE**.
Solo se importan evaluaciones CVSS 4.0. Si hay varias, selecciona una por su
fuente y tipo (Primary/Secondary). Se completan score y severidad; CWE se
completa únicamente si estaba vacío. El título se introduce manualmente.
Estado y fecha de detección permanecen locales. Revisa los datos y pulsa
Guardar: consultar NVD no modifica SQL Server por sí solo.

Si no hay CVSS 4.0, se puede guardar sin score ni severidad. Se conserva NULL,
no cero; nunca se sustituye CVSS 3.1. La columna Score muestra Sin evaluación 4.0.
El formulario permite revisar versión, vector, evaluador y fecha de consulta.
Cambiar manualmente el score o la severidad elimina la procedencia importada.
Cambiar el CVE elimina el score importado para evitar asociarlo a otro CVE.
Los datos descriptivos de un CVE siguen siendo compartidos entre instalaciones.

## Configuración

La consulta pública funciona sin API key. Para usar tu clave NVD, configura
la variable de entorno `VULNTRACK_NVD_API_KEY` antes de iniciar la aplicación.
No se almacena la clave en código, SQL ni en registros de diagnóstico.

Se usa la API oficial HTTPS:
https://services.nvd.nist.gov/rest/json/cves/2.0?cveId=CVE-AAAA-NNNN

Caché en memoria: hasta 128 CVEs, seis horas. Consultas espaciadas 6,2 segundos
sin clave o 650 ms con clave; no existe una sincronización masiva automática.
Conexión: 8 segundos; solicitud: 20 segundos. Como máximo un reintento por
HTTP 429/503; se respeta Retry-After y las esperas largas se informan al usuario.
Cerrar el diálogo cancela la consulta pendiente. Los errores de red conservan
los datos manuales y permiten volver a intentar.

## Base de datos y verificación

Aplicar `sql/vulnerabilidades.sql` para permitir Score/Severidad NULL y añadir
CvssVersion, CvssVector, CvssFuente, CvssTipo y CvssConsultaUtc.
La fecha importada se guarda en UTC; el formulario la presenta en America/Lima.

Pruebas sin red: `.\mvnw.cmd -B -o test`.
Para pruebas locales SQL activar `VULNTRACK_SQL_INTEGRATION=true`.
Para una consulta real a NVD activar `VULNTRACK_NVD_INTEGRATION=true`.

Referencias: https://nvd.nist.gov/developers/vulnerabilities
Esquema: https://csrc.nist.gov/schema/nvd/api/2.0/cve_api_json_2.0.schema
