# SystemHospital

Portal de citas médicas familiares. Esta rama cubre la etapa 4: acceso de médicos, reseñas, motivo de consulta obligatorio y cierre de las validaciones prioritarias.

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

El esquema incluye datos ficticios de médicos y horarios. El login de aplicación `hospital_app` sigue siendo de mínimo privilegio (`db_datareader` + `db_datawriter`).

### Credencial demo de médico (solo pruebas locales)

Para probar el flujo de médico en Docker o en un SQL Server local:

| Campo | Valor |
| --- | --- |
| Correo | `medico.demo@exampleclinic.test` |
| Contraseña | `MedicoDemo123` |
| Rol | `medico` |
| Médico vinculado | Elena Vargas (Medicina General) |

Esta cuenta es ficticia y solo sirve para desarrollo. No la uses en un entorno real. Los titulares se registran desde la aplicación.

## Docker

```bash
cp .env.example .env
# edita las contraseñas en .env
docker compose up --build
```

La aplicación queda en [http://localhost:8080](http://localhost:8080). SQL Server publica el puerto 1433.

SQL Server en contenedor necesita al menos 2 GB de RAM.

Si ya tenías un volumen de SQL Server de una etapa anterior, `db-init` vuelve a aplicar `db/schema.sql` y agrega las columnas, la tabla `Resenas` y la cuenta demo del médico.

## Despliegue manual en Tomcat

Exporta las variables de entorno en el proceso de Tomcat (`setenv.sh` o equivalente), copia `target/SystemHospital.war` a `webapps/` y arranca Tomcat.

## Etapa 4

- Roles en `Usuarios`: `titular` y `medico`, con `doctor_id` para vincular la cuenta médica.
- Tras el login, el médico entra a `AgendaMedica.jsp` y el titular sigue al portal de pacientes.
- `AutenticacionFilter` separa páginas y servlets: el médico no reserva ni califica; el titular no abre la agenda médica.
- El médico solo ve y completa sus propias citas `Reservada`. No puede completar citas ajenas ni canceladas.
- El titular califica una cita `Completada` (1 a 5 estrellas y comentario opcional). Hay una reseña por cita y `Doctores.rating` se recalcula solo.
- El motivo de consulta es obligatorio al agendar, en servidor y en el formulario.
- Validación de registro de usuario y de pacientes/familiares en servidor (DNI de 8 dígitos, correo, teléfono, fecha no futura y longitudes).
- Correo duplicado al registrar usuario responde HTTP 409.
- Quitar pacientes archiva el registro (`Pacientes.activo = 0`) y conserva `Consultas`. No se puede archivar al titular. Si se vuelve a registrar el mismo DNI archivado, se reactiva y se revincula el historial.
- Un paciente no puede tener dos citas activas a la misma fecha y hora; el mensaje indica la hora y el médico de la cita existente.
- `Consultas.paciente_id` ya no usa `ON DELETE CASCADE`.

## Fuera de alcance (versión 2)

- Panel de administración para gestionar horarios de médicos y notificaciones reales por correo (SendGrid/Mailgun) quedan para la versión 2, fuera del plan de 5 etapas.

## Etapa 3

- JUnit 5 y Mockito cubren reglas de citas, permisos por usuario, BCrypt, escape XSS y validación de perfil.
- Los servicios reciben DAO y reloj por constructor para poder probarlos sin SQL Server.
- Un reloj fijo comprueba que, después de las 19:00 en `America/Lima`, la fecha de la cita no salta al día UTC siguiente.
- `.github/workflows/ci.yml` ejecuta `mvn --batch-mode clean test package` con Java 17 (Temurin).
- Validación de unicidad de DNI al registrar pacientes (responde HTTP 409 con mensaje claro si el DNI ya existe en `Pacientes` o coincide con el DNI del usuario titular) y `.gitattributes` para forzar saltos de línea LF en scripts `.sh`.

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
