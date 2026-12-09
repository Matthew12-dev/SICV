# Login, roles y tickets — versión interna

La aplicación inicia en `LoginView`, con el controlador FXML `LoginController`.
Se acepta usuario o correo. El rol se carga desde la cuenta; no se elige en el login.

## Cuentas de prueba

| Usuario      | Correo                      | Contraseña de prueba     | Rol          | Gestiona cuentas |
|--------------|-----------------------------|--------------------------|--------------|------------------|
| fernando.racchumi.v      | usuario@vulntrack.test      | Usuario.Prueba2026!      | Usuario      | No               |
| jostin.apaza.v      | tecnico@vulntrack.test      | Tecnico.Prueba2026!      | Técnico      | Sí               |
| matias.adauto.b | especialista@vulntrack.test | Especialista.Prueba2026! | Especialista | No               |

Los hashes iniciales están en `CredencialesPrueba.java` y en la migración SQL.
Se usa PBKDF2-HMAC-SHA256 con 600000 iteraciones y una sal por cuenta.
Las claves nuevas usan sal aleatoria; las contraseñas no aparecen en el código principal.
La migración solo crea las cuentas iniciales si no existen: no restablece claves al reejecutarla.

Cinco intentos incorrectos bloquean la cuenta durante cinco minutos. La sesión
expira tras 30 minutos de inactividad; se puede cerrar desde cualquier vista.
Cambiar contraseña requiere la actual. Un restablecimiento por el gestor obliga
a cambiar la contraseña temporal en el siguiente acceso.

## Permisos y alcance

- Usuario: consulta global de activos, software, hallazgos e historial de tickets, sin modificaciones.
- Técnico: inventario y software de cualquier área, registro de hallazgos NO MITIGADOS,
  propuestas de corrección de CVE, creación y seguimiento de sus tickets,
  validación, devolución y reapertura. No puede cambiar el estado manualmente.
- Especialista: tickets asignados, información relacionada, registro de hallazgos,
  corrección de datos descriptivos, aceptación/rechazo y presentación de informes.
  No puede modificar el inventario ni validar sus propias mitigaciones.
- Gestionar cuentas es un permiso independiente del rol. El Técnico de prueba
  lo tiene explícitamente. Permite crear, editar, desactivar,
  especialidad, roles, este permiso y restablecer contraseñas, con reautenticación.

Los tres roles son independientes del área. No se asignan áreas a las cuentas;
Área y Área ID son datos descriptivos del activo. Se conservan las asignaciones
históricas de CuentaArea sin utilizarlas para autorizar operaciones.

## Flujo de mitigación

1. En Software → Vulnerabilidades, el Técnico selecciona un hallazgo y pulsa
   Solicitar ticket de mitigación. Selecciona un especialista activo autorizado
   de cualquier área; se muestran especialidad y cantidad de tickets activos.
2. Describe solicitud/evidencia inicial, prioridad y fecha objetivo. Solo puede
   haber un ticket activo por hallazgo.
3. El Especialista abre Tickets y acepta o rechaza con motivo. Solo el asignado
   puede aceptar. El Técnico puede reasignar o cancelar dentro de los estados permitidos.
4. En EN ATENCIÓN, el Especialista presenta un informe obligatorio: acción,
   intervención, versiones cuando proceda, fecha, método/resultado de verificación,
   limitaciones/riesgo residual y evidencia o referencia. Se puede adjuntar un
   PNG/JPG/PDF/TXT/LOG de hasta 5 MB. Los adjuntos se almacenan en SQL y no se ejecutan.
5. El ticket queda PENDIENTE DE VALIDACIÓN; el hallazgo sigue NO MITIGADO.
6. El Técnico revisa Detalle y Adjuntos. VALIDAR registra comentario y cambia
   atómicamente a CERRADO y MITIGADO. DEVOLVER exige motivo y vuelve a EN ATENCIÓN.
7. REABRIR vuelve a EN ATENCIÓN y NO MITIGADO, manteniendo informes e historial.

El CVSS publicado no cambia al mitigar. El estado y la fecha pertenecen al
hallazgo del software concreto. Al guardar un CVE existente se actualiza su ficha
compartida. El Técnico también puede enviar una propuesta con **Proponer corrección**.
El Especialista puede revisarla, aplicar el cambio con **Editar** y registrar
la resolución. Los registros con tickets/historial no se borran:
las relaciones SQL conservan su trazabilidad. Las cuentas se desactivan.

## Navegación

Usuario/Técnico inician en Inventario; Especialista en su bandeja Tickets.
El encabezado muestra cuenta/rol, Tickets, Cuentas si está autorizado,
Cambiar contraseña y Cerrar sesión. Las flechas y Escape conservan su función.
Las vistas vuelven a consultar al regresar para mostrar una mitigación recién validada.

## Instalación y pruebas

Aplicar en orden con una cuenta SQL administrativa:

1. `sql/inventario.sql`
2. `sql/softwares.sql`
3. `sql/vulnerabilidades.sql`
4. `sql/cuentas-tickets.sql`

En este equipo se aplicó la migración de cuentas/tickets. No se cambian las
credenciales del login técnico de conexión definido en db.local.properties.
Los permisos se comprueban en repositorios/servicios; SQL filtra Inventario por
cuenta activa mediante SESSION_CONTEXT: Usuario tiene consulta global, Técnico
tiene acceso global al inventario y Especialista a sus tickets asignados. SQL deniega UPDATE del
estado del hallazgo al login de la aplicación: la validación y reapertura pasan
por un procedimiento transaccional. Se auditan inicios, cambios y transiciones.

Esta es la versión interna solicitada: las credenciales de prueba son públicas
y la conexión JDBC sigue siendo compartida por el cliente de escritorio.
SESSION_CONTEXT es identidad aportada por este cliente; una persona que controle
el binario o tenga las credenciales JDBC puede suplantarla. No constituye una
frontera de autenticación frente a clientes hostiles. Para desplegar fuera del
entorno interno, la autenticación y el acceso JDBC deben pasar a un servicio
independiente con identidades verificadas en el servidor y secretos fuera del cliente.

Pruebas sin SQL: `.\mvnw.cmd -B -o test`.
Activar `VULNTRACK_SQL_INTEGRATION=true` para pruebas de permisos y del flujo completo.
Estas pruebas usan las cuentas internas, crean datos temporales y los eliminan
con sqlcmd administrativo local; el historial de auditoría de las pruebas se conserva.
No se deben ejecutar contra una base de producción.
