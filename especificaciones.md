
# SIGEA — Especificaciones del Backend

## 1. Descripción del proyecto

SIGEA (Sistema de Gestión y Seguimiento Académico) es una plataforma web para gestionar la información académica de una institución educativa.

El backend proporciona una API REST para que:

- **Estudiantes:** consulten calificaciones, revisen actividades y entreguen trabajos.
- **Profesores:** administren asistencia, publiquen actividades, califiquen entregas y registren notas.
- **Padres o acudientes:** consulten el perfil académico de sus hijos mediante el número de documento del estudiante y un código OTP.

El backend es responsable de la autenticación, autorización, validación de reglas de negocio, persistencia de datos y protección de la información académica.

## 2. Objetivos

- Implementar una API REST segura y documentada.
- Administrar estudiantes, profesores, grupos y asignaturas.
- Gestionar matrículas y asignaciones docentes.
- Registrar y consultar asistencia.
- Publicar actividades y recibir entregas.
- Registrar calificaciones y calcular promedios.
- Permitir el acceso temporal de acudientes mediante OTP.
- Garantizar que cada usuario acceda únicamente a la información autorizada.
- Mantener una arquitectura sencilla, mantenible y adecuada para un MVP.

## 3. Tecnologías

| Tecnología | Uso |
|---|---|
| Java 21 | Lenguaje de programación |
| Spring Boot 4.1.1 | Framework principal |
| Spring Web | API REST |
| Spring Security | Autenticación y autorización |
| Spring Data JPA | Persistencia |
| Hibernate | ORM |
| MySQL 8.0.16+ | Base de datos |
| Bean Validation | Validación de datos |
| Flyway | Migraciones de base de datos |
| JWT | Autenticación de estudiantes y profesores |
| springdoc-openapi | Documentación de API |
| Maven | Gestión de dependencias |
| JUnit 5 | Pruebas unitarias |
| Mockito | Simulación de dependencias en pruebas |

### Restricciones técnicas

- Utilizar una arquitectura de monolito modular.
- No implementar microservicios.
- No incorporar Redis en el MVP.
- No permitir acceso directo a MySQL desde el frontend.
- No depender exclusivamente del frontend para aplicar permisos.
- Gestionar el esquema mediante Flyway.

## 4. Arquitectura

```text
Frontend React
      |
      v
API REST - Spring Web
      |
      v
Spring Security
      |
      v
Controllers
      |
      v
Services
      |
      v
Repositories
      |
      v
Spring Data JPA / Hibernate
      |
      v
MySQL
```

### Responsabilidades

- **Controllers:** recibir solicitudes HTTP y devolver respuestas JSON.
- **Services:** implementar reglas de negocio, permisos y transacciones.
- **Repositories:** consultar y persistir entidades.
- **Entities:** representar las tablas de la base de datos.
- **DTOs:** definir los datos de entrada y salida de la API.
- **Security:** autenticar usuarios y autorizar operaciones.
- **Exceptions:** centralizar el manejo de errores.

## 5. Estructura del proyecto

```text
src/main/java/com/sigea/
├── SigeaApplication.java
├── config/
├── security/
├── common/
│   ├── exception/
│   ├── response/
│   └── validation/
├── auth/
├── users/
├── students/
├── guardians/
├── academic/
├── attendance/
├── activities/
├── submissions/
├── assessments/
├── grades/
├── guardianaccess/
└── dashboard/
```

Cada módulo debe contener únicamente las clases necesarias para su responsabilidad. No crear clases vacías ni capas innecesarias.

## 6. Modelo de datos

La base de datos MySQL utilizará las siguientes tablas:

| Tabla | Responsabilidad |
|---|---|
| `usuarios` | Cuentas de estudiantes y profesores. |
| `estudiantes` | Datos personales y documento de identidad. |
| `acudientes` | Datos y contactos de padres o responsables. |
| `estudiantes_acudientes` | Relaciones autorizadas entre estudiantes y acudientes. |
| `grupos_academicos` | Grados, grupos y años lectivos. |
| `matriculas` | Relación entre estudiantes y grupos. |
| `asignaturas` | Catálogo de asignaturas. |
| `asignaciones_docentes` | Relación entre profesor, grupo y asignatura. |
| `asistencias` | Registro de asistencia por fecha. |
| `actividades` | Actividades publicadas por los profesores. |
| `entregas_actividades` | Entregas, calificaciones y observaciones. |
| `evaluaciones` | Evaluaciones y ponderaciones. |
| `calificaciones` | Notas obtenidas en evaluaciones. |
| `codigos_otp` | Códigos de verificación de acudientes. |

### Relaciones principales

- Un usuario estudiante debe estar asociado a un registro de estudiante.
- Un usuario profesor puede tener varias asignaciones docentes.
- Un estudiante puede tener varias matrículas históricas.
- Una asignación docente relaciona un profesor, un grupo y una asignatura.
- Una asignación docente puede tener varias actividades y evaluaciones.
- Un estudiante puede entregar una actividad una vez en el MVP.
- Un estudiante puede tener una calificación por evaluación.
- Un estudiante puede tener varios acudientes autorizados.
- Cada OTP debe estar vinculado a una relación activa entre estudiante y acudiente.

## 7. Roles y permisos

### 7.1. Estudiante

Puede:

- Iniciar y cerrar sesión.
- Consultar su perfil académico.
- Consultar calificaciones y promedios.
- Consultar actividades publicadas.
- Entregar actividades.
- Consultar el estado de sus entregas.
- Consultar observaciones del profesor.
- Consultar su asistencia.

No puede modificar notas ni asistencia, calificar actividades o consultar información privada de otros estudiantes.

### 7.2. Profesor

Puede:

- Iniciar y cerrar sesión.
- Consultar sus grupos y asignaturas asignados.
- Consultar estudiantes matriculados en sus grupos.
- Registrar y modificar asistencia autorizada.
- Crear, editar y publicar actividades.
- Consultar entregas de estudiantes.
- Calificar actividades.
- Crear evaluaciones.
- Registrar y modificar calificaciones autorizadas.

No puede modificar recursos de asignaciones docentes ajenas ni calificar estudiantes fuera de sus grupos autorizados.

### 7.3. Padre o acudiente

Puede:

- Ingresar el documento del estudiante.
- Solicitar y verificar un código OTP.
- Consultar temporalmente el perfil académico autorizado.
- Consultar calificaciones, actividades y asistencia.
- Cerrar la sesión de consulta.

El acudiente tendrá acceso de solo lectura. No podrá modificar datos académicos ni consultar estudiantes que no estén vinculados a él mediante una relación autorizada.

## 8. Autenticación y seguridad

### 8.1. Estudiantes y profesores

Implementar autenticación mediante correo y contraseña.

Requisitos:

- Almacenar contraseñas con BCrypt o un algoritmo equivalente aprobado.
- Nunca almacenar contraseñas en texto plano.
- Emitir JWT después de una autenticación correcta.
- Validar firma y expiración del token.
- Configurar expiración de los tokens.
- No incluir contraseñas, hashes ni información innecesaria en los tokens.
- Proteger los endpoints según el rol.
- Responder con `401 Unauthorized` cuando no exista autenticación válida.
- Responder con `403 Forbidden` cuando el usuario no tenga permisos.

### 8.2. Acceso de acudientes mediante OTP

Flujo:

1. El acudiente introduce el documento del estudiante.
2. El backend identifica si existe una relación autorizada.
3. Se genera un OTP de seis dígitos.
4. Se envía a un correo o teléfono previamente verificado.
5. El acudiente introduce el código.
6. El backend verifica el código.
7. Se crea una sesión temporal de solo lectura.
8. El acudiente consulta la información autorizada.
9. La sesión finaliza por expiración o cierre explícito.

Reglas de seguridad:

- El OTP tendrá una vigencia de cinco minutos.
- Cada código será de uso único.
- Se permitirán como máximo cinco intentos.
- Se limitarán las solicitudes por documento e IP.
- Los códigos se almacenarán como hashes.
- Los códigos anteriores se invalidarán cuando corresponda al generar uno nuevo.
- No se revelará si un documento pertenece a un estudiante registrado.
- Se comprobará la relación activa entre estudiante y acudiente.
- No se permitirá acceder a otro estudiante modificando parámetros de la solicitud.
- La sesión temporal deberá expirar automáticamente.
- Los códigos y datos sensibles no se registrarán en logs.

El envío real requiere un proveedor de correo o SMS. En desarrollo se podrá utilizar un adaptador simulado, separado de la configuración de producción.

La sesión de acudiente será independiente de la autenticación de estudiantes y profesores y estará limitada a los recursos autorizados.

## 9. API REST

Prefijo general:

`/api/v1`

Todas las respuestas utilizarán JSON, salvo operaciones de archivos que requieran otro formato.

### 9.1. Autenticación

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/auth/login` | Iniciar sesión. |
| POST | `/auth/logout` | Cerrar sesión o revocar el token según el mecanismo implementado. |
| GET | `/auth/me` | Consultar el usuario autenticado. |

### 9.2. Estudiantes

| Método | Endpoint | Descripción |
|---|---|---|
| GET | `/students/me` | Consultar perfil propio. |
| GET | `/students/me/grades` | Consultar calificaciones propias. |
| GET | `/students/me/activities` | Consultar actividades propias. |
| GET | `/students/me/attendance` | Consultar asistencia propia. |
| GET | `/students/me/dashboard` | Consultar resumen académico. |

### 9.3. Grupos y asignaciones docentes

| Método | Endpoint | Descripción |
|---|---|---|
| GET | `/teachers/me/assignments` | Consultar asignaciones propias. |
| GET | `/assignments/{id}/students` | Consultar estudiantes de una asignación autorizada. |

### 9.4. Asistencia

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/assignments/{id}/attendance` | Registrar asistencia por fecha. |
| GET | `/assignments/{id}/attendance?date=YYYY-MM-DD` | Consultar asistencia por fecha. |
| PUT | `/attendance/{id}` | Modificar un registro autorizado. |
| GET | `/students/{id}/attendance` | Consultar asistencia con permisos suficientes. |

Estados permitidos:

- `PRESENTE`
- `AUSENTE`
- `TARDE`
- `JUSTIFICADO`

No se permitirán registros duplicados para el mismo estudiante, asignación y fecha.

### 9.5. Actividades

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/assignments/{id}/activities` | Crear una actividad. |
| GET | `/assignments/{id}/activities` | Consultar actividades de una asignación. |
| GET | `/activities/{id}` | Consultar una actividad autorizada. |
| PUT | `/activities/{id}` | Editar una actividad autorizada. |
| PATCH | `/activities/{id}/publish` | Publicar una actividad. |

Los estudiantes solo podrán consultar actividades publicadas que correspondan a sus asignaturas.

### 9.6. Entregas de actividades

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/activities/{id}/submissions` | Registrar una entrega propia. |
| GET | `/activities/{id}/submissions` | Consultar entregas para el profesor autorizado. |
| GET | `/submissions/{id}` | Consultar una entrega autorizada. |
| PATCH | `/submissions/{id}/grade` | Calificar una entrega. |

Una entrega podrá contener texto o una referencia a un archivo. Si se habilita la carga de archivos, deberán validarse tipo, tamaño y almacenamiento.

### 9.7. Evaluaciones y calificaciones

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/assignments/{id}/assessments` | Crear una evaluación. |
| GET | `/assignments/{id}/assessments` | Consultar evaluaciones. |
| PUT | `/assessments/{id}` | Editar una evaluación autorizada. |
| POST | `/assessments/{id}/grades` | Registrar calificaciones. |
| PUT | `/grades/{id}` | Modificar una calificación autorizada. |
| GET | `/assignments/{id}/grades` | Consultar notas de una asignación. |

### 9.8. Acceso de acudientes

| Método | Endpoint | Descripción |
|---|---|---|
| POST | `/guardian-access/request` | Solicitar OTP. |
| POST | `/guardian-access/verify` | Verificar OTP y crear sesión temporal. |
| GET | `/guardian-access/profile` | Consultar perfil académico autorizado. |
| GET | `/guardian-access/grades` | Consultar calificaciones. |
| GET | `/guardian-access/activities` | Consultar actividades y estados. |
| GET | `/guardian-access/attendance` | Consultar asistencia. |
| POST | `/guardian-access/logout` | Finalizar sesión temporal. |

Los endpoints de acudientes deben identificar al estudiante autorizado a partir de la sesión validada, no de un identificador libre proporcionado por el cliente.

Los endpoints administrativos para crear estudiantes, profesores, grupos, matrículas y acudientes deberán incorporarse cuando se implemente el módulo de administración. Todas las operaciones de escritura deberán requerir autorización.

## 10. Reglas de negocio

### 10.1. Calificaciones

- Las notas estarán entre `0.0` y `5.0`.
- Las notas tendrán un decimal.
- Cada calificación pertenecerá a un estudiante y una evaluación.
- No se duplicarán calificaciones para el mismo estudiante y evaluación.
- El profesor solo podrá calificar en asignaciones autorizadas.
- El estudiante solo podrá consultar sus propias calificaciones.

### 10.2. Promedios

Fórmula del promedio ponderado:

```text
Promedio = SUM(nota * ponderacion) / SUM(ponderacion)
```

El backend deberá:

- Calcular promedios por asignatura.
- Definir y documentar cómo se calcula el promedio general.
- Excluir evaluaciones sin calificación del promedio provisional.
- Informar si existen evaluaciones pendientes.
- Diferenciar promedios provisionales y definitivos.
- Considerar definitivo un promedio cuando las evaluaciones requeridas estén calificadas y las ponderaciones activas sumen el 100 %.
- Impedir que la suma de ponderaciones activas supere el 100 %.

La validación de ponderaciones deberá considerar transacciones y operaciones concurrentes.

### 10.3. Asistencia

- Cada estudiante tendrá como máximo un registro por asignación y fecha.
- El estudiante deberá estar matriculado en el grupo correspondiente.
- El profesor deberá estar autorizado para la asignación.
- Se calcularán porcentajes de asistencia.
- Se registrará quién creó o modificó cada asistencia.

### 10.4. Actividades y entregas

- Solo las actividades publicadas estarán disponibles para los estudiantes.
- Cada estudiante tendrá una entrega por actividad en el MVP.
- La entrega podrá incluir texto o una referencia a un archivo.
- La calificación será opcional hasta que el profesor la registre.
- Las notas de actividades se distinguirán de las evaluaciones independientes.
- El profesor podrá proporcionar retroalimentación.
- Las reglas para entregas tardías deberán ser explícitas.

### 10.5. Integridad académica

Antes de aceptar asistencia, entregas o calificaciones, el backend comprobará las relaciones entre estudiante, matrícula, grupo, asignación docente y recurso académico.

Las claves foráneas garantizan la existencia de registros relacionados, pero no sustituyen estas validaciones de negocio.

## 11. Validaciones y errores

Utilizar Bean Validation en los DTOs y un mecanismo centralizado de manejo de excepciones.

Validaciones mínimas:

- Campos obligatorios.
- Formato de correo.
- Longitud de cadenas.
- Unicidad de documentos y correos.
- Rango de calificaciones.
- Rango de ponderaciones.
- Existencia de entidades relacionadas.
- Estado activo de las relaciones académicas.
- Autorización sobre los recursos.
- Validez y expiración del OTP.

### Formato de error

```json
{
  "timestamp": "2026-10-15T12:00:00Z",
  "status": 400,
  "error": "VALIDATION_ERROR",
  "message": "La nota debe estar entre 0.0 y 5.0",
  "path": "/api/v1/grades/15"
}
```

No se deben devolver trazas internas, contraseñas, hashes, tokens ni datos sensibles.

### Códigos HTTP

| Código | Uso |
|---|---|
| 200 | Solicitud exitosa. |
| 201 | Recurso creado. |
| 204 | Operación exitosa sin contenido de respuesta. |
| 400 | Solicitud inválida. |
| 401 | Autenticación requerida o inválida. |
| 403 | Operación no autorizada. |
| 404 | Recurso no encontrado o no accesible. |
| 409 | Conflicto de unicidad o estado. |
| 429 | Límite de solicitudes excedido. |
| 500 | Error interno inesperado. |

## 12. Configuración

Utilizar variables de entorno para los valores sensibles.

Ejemplo de configuración en `application.properties`:

```properties
spring.application.name=sigea

spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/sigea}
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

spring.jpa.hibernate.ddl-auto=validate

spring.flyway.enabled=true

jwt.secret=${JWT_SECRET}
jwt.expiration-ms=${JWT_EXPIRATION_MS}
```

Requisitos:

- No almacenar credenciales reales en el repositorio.
- No utilizar `ddl-auto=update` para gestionar cambios del esquema.
- Versionar las migraciones con Flyway.
- Mantener configuraciones separadas para desarrollo y producción.
- Restringir CORS a los orígenes autorizados.
- Mantener habilitada la validación de certificados en producción.

## 13. Migraciones de base de datos

Guardar los scripts SQL en:

```text
src/main/resources/db/migration/
├── V1__crear_tablas_iniciales.sql
├── V2__crear_indices.sql
└── V3__insertar_datos_iniciales.sql
```

Las migraciones aplicadas no deben modificarse en entornos compartidos o productivos. Los cambios deben agregarse mediante nuevas versiones.

El esquema inicial deberá corresponder a las tablas definidas en el SQL de SIGEA para MySQL.

## 14. Pruebas

### Pruebas unitarias

Validar:

- Cálculo de promedios.
- Validación de notas.
- Reglas de ponderación.
- Autorización de profesores.
- Validación de relaciones académicas.
- Expiración y uso único de OTP.

### Pruebas de integración

Validar:

- Autenticación y autorización.
- Persistencia en MySQL.
- Creación de estudiantes y matrículas.
- Registro de asistencia.
- Publicación y entrega de actividades.
- Registro y consulta de calificaciones.
- Acceso temporal de acudientes.
- Rechazo de solicitudes no autorizadas.

### Criterios mínimos de aceptación

- Un estudiante solo puede consultar su información.
- Un profesor solo puede modificar información de sus asignaciones autorizadas.
- No se aceptan notas inferiores a `0.0` ni superiores a `5.0`.
- No se duplican asistencias para la misma asignación, estudiante y fecha.
- No se duplican entregas para una actividad y estudiante.
- Un OTP expirado o usado no permite acceso.
- Un acudiente no puede consultar estudiantes sin una relación autorizada.
- Las reglas de negocio se aplican desde el backend, no únicamente desde el frontend.

## 15. Orden de implementación del MVP

1. Configuración del proyecto y conexión con MySQL.
2. Migraciones con Flyway y entidades JPA.
3. Autenticación con Spring Security.
4. Gestión de estudiantes, grupos, matrículas y asignaciones docentes.
5. Consulta de asignaturas y estudiantes por profesor.
6. Registro y consulta de asistencia.
7. Publicación y consulta de actividades.
8. Entrega y calificación de actividades.
9. Registro de evaluaciones y calificaciones.
10. Cálculo de promedios y dashboards.
11. Acceso de acudientes mediante OTP.
12. Pruebas, documentación y preparación para despliegue.

Priorizar el funcionamiento de los flujos académicos principales antes de implementar funcionalidades secundarias.

## 16. Documentación de la API

Documentar los endpoints mediante OpenAPI y Swagger UI.

La documentación debe especificar:

- Método HTTP.
- Ruta.
- Parámetros.
- DTO de entrada.
- Estructura de respuesta.
- Códigos HTTP posibles.
- Requisitos de autenticación.
- Permisos necesarios.
- Validaciones relevantes.

## 17. Criterio de finalización

El backend se considerará listo para la primera entrega cuando:

- El proyecto pueda ejecutarse localmente.
- La conexión con MySQL funcione.
- Las migraciones se apliquen correctamente.
- La autenticación y autorización estén implementadas.
- Los flujos de asistencia, actividades y calificaciones funcionen.
- El acceso de acudientes esté protegido mediante OTP y sesión temporal.
- Las validaciones y pruebas críticas estén implementadas.
- La API esté documentada.
- Existan instrucciones reproducibles de instalación y ejecución.
