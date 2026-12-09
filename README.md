# SIGEA Backend

API REST del Sistema de Gestión y Seguimiento Académico (SIGEA). Centraliza la información
académica de estudiantes, profesores y acudientes: autenticación, consulta del portal del
estudiante, gestión docente de asistencia, actividades, entregas y calificaciones, y acceso de
solo lectura para acudientes mediante verificación OTP.

El proyecto forma parte del programa Tecnólogo en Análisis y Desarrollo de Software (ADSO) del
SENA. Todos los datos de la semilla local son ficticios.

## Stack

| Componente | Versión |
|---|---|
| Java | 21 |
| Spring Boot | 4.1.1 |
| Spring Security + OAuth2 Resource Server | JWT |
| Spring Data JPA + Hibernate | MySQL 8 |
| Flyway | Migraciones versionadas |
| MySQL | 8.0.36 |
| springdoc-openapi | Swagger UI |
| Maven Wrapper | `./mvnw` |
| Tests | JUnit 5, MockMvc, Testcontainers |

## Requisitos

- Java 21 (`java -version`).
- Docker y Docker Compose (base de datos local y Testcontainers).
- No hace falta instalar Maven: el repositorio incluye `./mvnw`.

## Inicio rápido

### 1. Base de datos

```bash
docker compose up -d --wait
```

El contenedor `sigea-mysql` crea la base `sigea` y el usuario `sigea_app` en el primer arranque.
La primera inicialización puede tardar varios minutos; el healthcheck espera hasta 240 segundos.

### 2. Variables de entorno

```bash
cp .env.example .env
```

Editá `.env` y generá secretos reales para desarrollo:

```bash
openssl rand -base64 48   # JWT_SECRET
openssl rand -base64 48   # OTP_HASH_SECRET
```

Los valores por defecto de `docker-compose.yml` (`sigea_app` / `sigea_local`) coinciden con
`.env.example`. `.env` está ignorado por Git: nunca se commitea.

### 3. Aplicación

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

El perfil `local` es obligatorio para cargar la semilla de demostración. Sin ese perfil, Flyway
sólo aplica el esquema y la base queda vacía.

Verificación:

```bash
curl http://localhost:8080/actuator/health
# {"status":"UP"}
```

Documentación interactiva:

- Swagger UI: <http://localhost:8080/swagger-ui/index.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

### 4. Frontend

La API permite un único origen por CORS. El valor por defecto es:

```properties
FRONTEND_URL=http://localhost:5173
```

## Perfiles

| Perfil | Semilla | SQL en logs | Correo OTP |
|---|---|---|---|
| `local` | Sí (`V900`–`V903`) | Sí | Archivo en `target/local-otp/` |
| `prod` | No | No | SMTP |
| Sin perfil | No | No | Requiere configuración explícita |

El perfil `local` también habilita `spring.flyway.out-of-order` porque las migraciones de esquema
(`V1`–`V6`) tienen versiones menores que las semillas (`V900+`). Una base local creada antes de
una nueva migración de esquema puede aplicarla sin intervención manual. En producción y en tests
ese ajuste no está activo.

## Semilla local

La semilla es ficticia pero coherente con el año lectivo 2026 y el periodo 4 en curso:

| Tabla | Filas |
|---|---:|
| `estudiantes` | 25 |
| `grupos_academicos` | 3 (8A, 8B, 9A) |
| `asignaturas` | 6 |
| `asignaciones_docentes` | 10 |
| `evaluaciones` | 27 |
| `calificaciones` | 143 |
| `asistencias` | 156 |
| `actividades` | 30 |
| `entregas_actividades` | 43 |

Las notas no registradas se representan por ausencia de fila en `calificaciones`; la API las
expone como `null`, nunca como cero.

### Cuentas de demostración

Contraseña para todas: `Sigea#2026`

| Correo | Rol | Grupo |
|---|---|---|
| `andres.rodriguez@sigea.local` | Profesor | 8A y 8B |
| `laura.gomez@sigea.local` | Profesora | 8A y 8B |
| `carlos.ramirez@sigea.local` | Profesor | 9A |
| `juan.perez@sigea.local` | Estudiante | 8A |
| `ana.restrepo@sigea.local` | Estudiante | 8A |
| `luis.rios@sigea.local` | Estudiante | 8B |
| `sofia.lopera@sigea.local` | Estudiante | 9A |

Para probar el portal de acudientes, usá el documento `1000000001` (`TARJETA_IDENTIDAD`). Con el
perfil `local`, el código OTP se escribe en `target/local-otp/`.

## API

Base: `/api/v1`. Los endpoints de estudiante y profesor requieren `Authorization: Bearer <token>`;
el login y la solicitud/verificación de OTP son públicos.

### Autenticación

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/auth/login` | Login con correo y contraseña |
| `GET` | `/auth/me` | Identidad de la sesión |

### Portal del estudiante

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/students/me` | Perfil y matrícula activa |
| `GET` | `/students/me/dashboard` | Promedio, asistencia y resumen |
| `GET` | `/students/me/grades` | Calificaciones por asignatura |
| `GET` | `/students/me/activities` | Actividades publicadas |
| `GET` | `/students/me/submissions` | Entregas del estudiante |
| `GET` | `/students/me/attendance` | Asistencia registrada |
| `POST` | `/activities/{id}/submissions` | Registrar una entrega |

### Panel del profesor

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/teachers/me/assignments` | Asignaciones del docente |
| `GET` | `/assignments/{id}/students` | Estudiantes del grupo |
| `GET` | `/assignments/{id}/attendance` | Asistencia por fecha |
| `POST` | `/assignments/{id}/attendance` | Registrar asistencia |
| `GET` | `/assignments/{id}/activities` | Actividades (incluye borradores) |
| `POST` | `/assignments/{id}/activities` | Crear actividad |
| `PATCH` | `/activities/{id}/publish` | Publicar actividad |
| `GET` | `/activities/{id}/submissions` | Entregas de una actividad |
| `PATCH` | `/submissions/{id}/grade` | Calificar entrega |
| `GET` | `/assignments/{id}/assessments` | Evaluaciones y ponderación acumulada |
| `POST` | `/assignments/{id}/assessments` | Crear evaluación |
| `GET` | `/assessments/{id}/grades` | Notas de una evaluación |
| `POST` | `/assessments/{id}/grades` | Registrar notas |

### Portal de acudientes

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/guardian-access/request` | Solicitar OTP con el documento del estudiante |
| `POST` | `/guardian-access/verify` | Verificar OTP y obtener sesión de solo lectura |
| `GET` | `/guardian-access/profile` | Perfil académico del estudiante |

Ejemplo de login:

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"correo":"andres.rodriguez@sigea.local","password":"Sigea#2026"}'
```

## Pruebas

```bash
./mvnw test
```

La suite usa Testcontainers con MySQL 8: Docker debe estar disponible. La primera ejecución
descarga la imagen. Al cierre de esta versión: **221 tests, 0 fallos**.

Para compilar sin ejecutar tests:

```bash
./mvnw clean package -DskipTests
java -jar target/sigea-backend-0.0.1-SNAPSHOT.jar
```

## Estructura

```text
src/main/java/com/sigea
├── auth/              Login, JWT y contrato de identidad
├── academic/          Reglas y cálculo del promedio ponderado
├── activities/        Actividades y entregas
├── assessments/       Evaluaciones y ponderaciones
├── attendance/        Asistencia
├── files/             Almacenamiento y descarga de archivos
├── grades/            Calificaciones
├── guardianaccess/    OTP y sesión de solo lectura
├── guardians/         Vínculo acudiente–estudiante
├── studentportal/     Read-model del estudiante
├── teacherworkspace/  Read-model y escritura del docente
├── students/          Estudiantes y matrículas
├── users/             Cuentas y roles
├── security/          Default-deny, CORS y JWT
├── config/            OpenAPI y configuración transversal
└── common/            Excepciones, errores y envío de OTP

src/main/resources/db/migration           Esquema MySQL (V1–V8) — perfil `local`
src/main/resources/db/migration-postgres  Esquema PostgreSQL (V1–V8) — perfil `prod`
src/main/resources/db/seed                Semilla local (V900–V903)
```

### Convención de paquetes

Cada funcionalidad se organiza en capas dentro de su propio paquete:

```text
com.sigea.<funcionalidad>/
├── repository/   Spring Data y repositorios de lectura
├── service/      Lógica de negocio
├── controller/   Endpoints REST
└── dto/          Requests y responses
```

Las entidades y los enums viven en la raíz del paquete de la funcionalidad. Un commit de
reestructuración mueve clases y actualiza imports: nunca mezcla lógica con un movimiento.

`common/`, `config/` y `security/` son transversales, no funcionalidades del dominio, por eso no
tienen esas capas. `common/` agrupa por concernimiento: `exception/`, `mail/` y `response/`.

El contrato HTTP público está congelado en `src/test/resources/openapi-contract.txt` y lo
valida `OpenApiContractIT`: reubicar un handler entre controllers no puede cambiar ni una ruta.

## Migraciones

- `V1`–`V8`: esquema MySQL del perfil `local` — autenticación, académico, calificaciones,
  actividades, usuarios, nombres de docentes, tipo/ponderación e infraestructura de archivos.
- `V1`–`V8` en `db/migration-postgres`: el mismo esquema en dialecto PostgreSQL para el perfil
  `prod`. Son ficheros paralelos: las migraciones MySQL ya aplicadas no se tocan.
- `V900`–`V903`: semilla exclusiva del perfil `local`.

Las migraciones aplicadas son inmutables: un cambio nuevo se agrega con otra versión. Flyway
valida el checksum al arrancar.

Las dos ramas avanzan juntas y hay dos pruebas que lo exigen:

- `PostgresSchemaIT` aplica `db/migration-postgres` sobre un PostgreSQL real (Testcontainers) y
  arranca el contexto con `ddl-auto=validate`: si una entidad no encaja con el esquema de
  producción, la prueba falla.
- `MigrationParityTest` compara las versiones Flyway de ambos árboles: una migración agregada a
  uno solo rompe la prueba. Compara versiones, no nombres de archivo.

## Seguridad

- Contraseñas con BCrypt; nunca se almacenan en texto plano.
- Sesiones con JWT de corta duración; no hay refresh token.
- Política de intentos fallidos de login en memoria.
- Códigos OTP hasheados con HMAC-SHA256 y secreto obligatorio.
- Política default-deny: cada ruta declara su alcance (`STUDENT`, `TEACHER` o `GUARDIAN`).
- CORS restringido a un único origen (`FRONTEND_URL`).
- Errores uniformes mediante el contrato `ApiError`; el login no revela si una cuenta existe.

## Variables de entorno

El contrato completo está en [`.env.example`](.env.example). Las obligatorias para arrancar son:

| Variable | Uso |
|---|---|
| `DB_URL` | JDBC de MySQL |
| `DB_USER` | Usuario de la aplicación |
| `DB_PASSWORD` | Contraseña de la aplicación |
| `JWT_SECRET` | Firma de los JWT de estudiante y profesor |
| `OTP_HASH_SECRET` | HMAC de los códigos OTP |
| `FRONTEND_URL` | Origen permitido por CORS |

Las demás (`JWT_EXPIRATION_MS`, `LOGIN_*`, `GUARDIAN_JWT_EXPIRATION_MS`, `OTP_*`, `MAIL_*`) tienen
valores por defecto razonables para desarrollo.
