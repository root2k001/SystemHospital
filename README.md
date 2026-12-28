# LuMed — Portal de citas médicas familiares

**LuMed** (`SystemHospital`) es un portal web para que una clínica familiar gestione citas sin depender de llamadas, hojas de cálculo ni agendas duplicadas. La familia registra al titular y a sus pacientes, reserva un horario real en hora de Perú y consulta el historial. Cada médico ve solo su agenda, marca las citas atendidas y recibe reseñas verificadas.

Este repositorio cubre la versión 1 completa: autenticación, pacientes, reserva, agenda médica, reseñas, pruebas automáticas y presentación del producto.

## Funcionalidades principales

- **Registro e inicio de sesión** con roles `titular` y `medico`. Las contraseñas se almacenan cifradas con BCrypt.
- **Gestión de pacientes y familiares** con validación de DNI único. Quitar un paciente archiva el registro (`activo = 0`) y conserva el historial: `Consultas.paciente_id` no usa `ON DELETE CASCADE`. Si se vuelve a registrar el mismo DNI archivado, el sistema lo reactiva y revincula el historial.
- **Reserva de citas** en hora de Perú (`America/Lima`). Los horarios ocupados se leen de citas reales. El servidor bloquea la doble reserva por médico y por paciente, exige el motivo de consulta, calcula precio e IGV (18 %) y registra un pago simulado declarado: `Pendiente` o `Pagado (simulado)`. No se piden datos de tarjeta.
- **Agenda médica**: cada doctor ve solo sus citas y puede marcarlas como `Completada`.
- **Reseñas verificadas** (1 a 5 estrellas y comentario opcional) solo después de una cita `Completada`. Hay una reseña por cita y `Doctores.rating` se recalcula solo.

Tras el login, el médico entra a `AgendaMedica.jsp` y el titular al portal de pacientes. `AutenticacionFilter` impide que un médico reserve o califique y que un titular abra la agenda médica.

## Arquitectura y tecnologías

| Capa | Tecnología |
| --- | --- |
| Lenguaje | Java 17 |
| Web | Jakarta Servlet 6 / Apache Tomcat 11, JSP |
| Base de datos | Microsoft SQL Server 2022 |
| Construcción | Maven |
| Entorno local | Docker Compose |
| Pruebas | JUnit 5 + Mockito |
| Integración continua | GitHub Actions (`.github/workflows/ci.yml`) |

Los servlets delegan las reglas de negocio a `service.*`. Los DAO solo consultan SQL Server. Las páginas JSP no abren conexiones a la base: cargan datos por servlet y escapan el contenido de usuario en el HTML y en el DOM.

## Instalación y ejecución

La vía principal es Docker Compose. Necesitas Docker, Docker Compose y al menos 2 GB de RAM libres para SQL Server.

### 1. Docker Compose (recomendado)

```bash
git clone https://github.com/root2k001/SystemHospital.git
cd SystemHospital
cp .env.example .env
```

Edita `.env` y reemplaza las contraseñas de ejemplo. Luego:

```bash
docker compose up --build
```

Abre [http://localhost:8080](http://localhost:8080). SQL Server publica el puerto `1433`.

Si ya existía un volumen de SQL Server de una etapa anterior, el servicio `db-init` vuelve a aplicar `db/schema.sql` y completa columnas, la tabla `Resenas` y la cuenta demo del médico.

### Cuenta demo de médico (solo pruebas locales)

Todos los médicos, horarios, correos y DNI del esquema son **datos 100 % ficticios**. Sirven para desarrollo y demostración.

| Campo | Valor |
| --- | --- |
| Correo | `medico.demo@exampleclinic.test` |
| Contraseña | `MedicoDemo123` |
| Rol | `medico` |
| Médico vinculado | Elena Vargas (Medicina General) |

No uses esta cuenta en un entorno real. Los titulares se registran desde la aplicación.

### 2. Despliegue manual en Tomcat

1. Instala Java 17, Maven 3.8+, SQL Server 2022 y Tomcat 11 (Jakarta Servlet 6).
2. Copia `.env.example` a `.env` o exporta las mismas variables en el proceso de Tomcat (`setenv.sh` o equivalente).
3. Crea la base y las tablas:

```bash
sqlcmd -S localhost -U sa -P 'tu-clave-sa' -C -I -i db/schema.sql
```

4. Crea el login de aplicación de mínimos privilegios (no uses `sa` en LuMed):

```sql
CREATE LOGIN hospital_app WITH PASSWORD = 'tu-clave', DEFAULT_DATABASE = SystemHospital;
USE SystemHospital;
CREATE USER hospital_app FOR LOGIN hospital_app;
ALTER ROLE db_datareader ADD MEMBER hospital_app;
ALTER ROLE db_datawriter ADD MEMBER hospital_app;
```

5. Compila el WAR y despliégalo:

```bash
mvn --batch-mode clean test package
```

Copia `target/SystemHospital.war` a `webapps/` de Tomcat y arranca el servidor.

### Variables de entorno

| Variable | Uso |
| --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | Servidor y base (`SystemHospital`) |
| `DB_USER`, `DB_PASSWORD` | Login de aplicación (`hospital_app`, no `sa`) |
| `DB_ENCRYPT`, `DB_TRUST_SERVER_CERTIFICATE` | TLS de JDBC |
| `MSSQL_SA_PASSWORD` | Solo para arrancar SQL Server en Docker |
| `SESSION_COOKIE_SECURE` | `true` solo detrás de HTTPS |

## Pruebas automáticas y CI

```bash
mvn --batch-mode clean test package
```

Las pruebas unitarias no necesitan SQL Server. Con JUnit 5 y Mockito cubren:

- reglas de reserva, ocupación, precio/IGV y código de cita;
- permisos por usuario y filtro de autenticación por rol;
- agenda médica (el médico solo completa sus propias citas);
- reseñas verificadas y recálculo de `Doctores.rating`;
- validación de pacientes, DNI único, archivo y revinculación;
- BCrypt, escape XSS y fechas en `America/Lima` (incluido el cambio de día después de las 19:00).

GitHub Actions ejecuta el mismo comando con Java 17 (Temurin) en cada `push` y `pull_request`. El WAR queda en `target/SystemHospital.war`.

## Capturas de pantalla

Sustituye cada marcador por la captura real de esa pantalla. No hay imágenes embebidas todavía, para evitar enlaces rotos.

1. **Inicio de sesión** — `Login.jsp`  
   _Marcador: captura del acceso a LuMed con el formulario de correo y contraseña._

2. **Pacientes** — `Pacientes.jsp`  
   _Marcador: captura del listado de pacientes y familiares del titular._

3. **Agendar cita** — `AgendarCita.jsp`  
   _Marcador: captura del asistente de reserva (especialidad, médico, horario y motivo)._

4. **Agenda médica** — `AgendaMedica.jsp`  
   _Marcador: captura de la agenda del médico con citas reservadas y la acción Completar._

5. **Reseñas** — `MisCitas.jsp`  
   _Marcador: captura de una cita completada con el formulario de estrellas y comentario._

## Seguridad y despliegue

- No subas `.env` ni credenciales reales al repositorio.
- La aplicación debe conectarse con el login de mínimos privilegios `hospital_app` (`db_datareader` + `db_datawriter`), nunca como `sa`.
- Detrás de HTTPS, activa `SESSION_COOKIE_SECURE=true`.
- En un despliegue real, rota cualquier clave antigua de SQL Server (`sa` y `hospital_app`) y cambia la contraseña de la cuenta demo.
- El pago de la versión 1 es una simulación declarada. No introduzcas datos de tarjeta.

## Versión 2 (fuera de alcance de v1)

Quedan para la versión 2, fuera del alcance de esta entrega:

- panel de administración para gestionar horarios de médicos;
- notificaciones reales por correo (SendGrid / Mailgun);
- pasarela de pagos real.

## Créditos

- Emilio Cueva (`@root2k001`)
- Colaborador `@Kevte10`
