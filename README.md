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
