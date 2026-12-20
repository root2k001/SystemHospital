# SystemHospital

Portal de citas médicas familiares. Esta rama cubre la etapa 3: pruebas automáticas de reglas de citas, permisos, contraseñas y validación, más verificación en GitHub Actions.

## Requisitos

- Java 17
- Maven 3.8+
- SQL Server 2019+ (o Docker)
- Tomcat 10.1 o 11 (Jakarta Servlet 6)

## Compilar y probar

```bash
mvn --batch-mode clean test package
```

El WAR queda en `target/SystemHospital.war`. Las pruebas unitarias no necesitan SQL Server: aíslan servicios, filtros y utilidades con JUnit 5 y Mockito. GitHub Actions ejecuta el mismo comando en cada `push` y `pull_request`.

## Configuración

Copia `.env.example` a `.env` y cambia las contraseñas. La aplicación lee:

| Variable | Uso |
| --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Servidor y base |
| `DB_USER`, `DB_PASSWORD` | Login de aplicación (`hospital_app`, no `sa`) |
| `DB_ENCRYPT`, `DB_TRUST_SERVER_CERTIFICATE` | TLS de JDBC |
| `SESSION_COOKIE_SECURE` | `true` solo detrás de HTTPS |

Nunca subas `.env` ni uses `sa` en la aplicación.

## Base de datos

1. Ejecuta `db/schema.sql` con `sqlcmd -I`.
2. Crea el login de aplicación (el script de Docker lo hace solo):

```sql
CREATE LOGIN hospital_app WITH PASSWORD = 'tu-clave', DEFAULT_DATABASE = SystemHospital;
USE SystemHospital;
CREATE USER hospital_app FOR LOGIN hospital_app;
ALTER ROLE db_datareader ADD MEMBER hospital_app;
ALTER ROLE db_datawriter ADD MEMBER hospital_app;
```

El esquema incluye datos ficticios de médicos y horarios. No hay usuarios precargados: regístrate desde la aplicación.

## Docker

```bash
cp .env.example .env
# edita las contraseñas en .env
docker compose up --build
```

La aplicación queda en [http://localhost:8080](http://localhost:8080). SQL Server publica el puerto 1433.

SQL Server en contenedor necesita al menos 2 GB de RAM.

## Despliegue manual en Tomcat

Exporta las variables de entorno en el proceso de Tomcat (`setenv.sh` o equivalente), copia `target/SystemHospital.war` a `webapps/` y arranca Tomcat.

## Etapa 3

- JUnit 5 y Mockito cubren reglas de citas, permisos por usuario, BCrypt, escape XSS y validación de perfil.
- Los servicios reciben DAO y reloj por constructor para poder probarlos sin SQL Server.
- Un reloj fijo comprueba que, después de las 19:00 en `America/Lima`, la fecha de la cita no salta al día UTC siguiente.
- `.github/workflows/ci.yml` ejecuta `mvn --batch-mode clean test package` con Java 17 (Temurin).
- Validación de unicidad de DNI al registrar pacientes (responde HTTP 409 con mensaje claro si el DNI ya existe en `Pacientes` o coincide con el DNI del usuario titular) y `.gitattributes` para forzar saltos de línea LF en scripts `.sh`.

## Etapa 4 (plan actualizado)

- **Acceso de médicos**: vista para que el médico consulte su agenda y marque citas como `Completada`.
- **Motivo de consulta obligatorio**: exigir el campo `motivo de consulta` al agendar una cita.
- **Reseñas y calificación de médicos**: nueva tabla de reseñas (`paciente_id`, `doctor_id`, `consulta_id`, puntuación de 1 a 5 y comentario opcional), vinculada a una cita `Completada` para que el paciente solo pueda calificar después de atendida la consulta, recalculando automáticamente la columna `Doctores.rating`.
- **Cierre de las 5 brechas de validación prioritarias**:
  - Validación en servidor al registrar usuario titular (campos obligatorios, formato de DNI, formato de correo, fecha de nacimiento no futura y longitudes máximas).
  - Correo duplicado en registro de usuario devolviendo HTTP 409 con mensaje claro en lugar de error 500.
  - Validación en servidor al registrar o editar paciente/familiar (formato de DNI, correo, teléfono, fecha de nacimiento y longitudes máximas).
  - Quitar `ON DELETE CASCADE` en la relación `Pacientes`–`Consultas`: al eliminar un paciente, archivar su historial de citas en lugar de borrarlo, y volver a vincular ese historial archivado si se vuelve a registrar el mismo DNI.
  - Impedir que un mismo paciente reserve con dos médicos distintos en la misma fecha y hora, mostrando una alerta con la hora y el médico de la cita ya existente.

## Fuera de alcance (versión 2)

- Panel de administración para gestionar horarios de médicos y notificaciones reales por correo (SendGrid/Mailgun) quedan para la versión 2, fuera del plan de 5 etapas.

## Etapa 2

- Los servlets delegan reglas de negocio a `service.*`; los DAO solo consultan SQL Server.
- `AgendarCita.jsp` ya no consulta la base: carga pacientes y horarios por servlet.
- Las fechas de cita se interpretan en `America/Lima`.
- Los horarios ocupados se leen de `Consultas` (`estado <> 'Cancelada'`).
- El servidor valida fecha futura, médico activo, agenda, `metodoPago` y `tipoReserva`.
- El precio, IGV (18%) y total se calculan con el precio del médico en la base.
- Un choque de reserva concurrente responde HTTP 409.
- «Pagar ahora» es una simulación declarada: `Pendiente` o `Pagado (simulado)`. No se piden datos de tarjeta.
- Los datos de usuario se escapan en JSP y en el DOM.
