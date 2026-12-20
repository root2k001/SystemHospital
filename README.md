# SystemHospital

Portal de citas médicas familiares. Esta rama cubre la etapa 2: capa de servicio, fechas en hora de Perú, horarios ocupados reales, validación de reservas en el servidor y protección XSS.

## Requisitos

- Java 17
- Maven 3.8+
- SQL Server 2019+ (o Docker)
- Tomcat 10.1 o 11 (Jakarta Servlet 6)

## Compilar

```bash
mvn clean package
```

El WAR queda en `target/SystemHospital.war`.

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
