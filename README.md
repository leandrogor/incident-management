# Gestión de Incidencias (Incident Management)

Aplicación web minimalista en **Java 17 + Spring Boot 3** para registrar y consultar incidencias técnicas de un equipo de soporte, con base de datos relacional **H2 en memoria**, API REST y frontend en **HTML, CSS y JavaScript vanilla** (sin frameworks).

---

## 1. Requisitos previos y ejecución rápida

Solo necesitas **Java 17 o superior** (el repositorio incluye Maven Wrapper, por lo que no hace falta tener Maven instalado).

### Arrancar la aplicación (un solo comando)

- **Linux / macOS:**
  ```bash
  ./mvnw spring-boot:run
  ```
- **Windows (PowerShell / CMD):**
  ```powershell
  .\mvnw.cmd spring-boot:run
  ```

Una vez iniciada:
- **Aplicación web:** http://localhost:8080
- **Consola H2 (opcional, para inspeccionar tablas):** http://localhost:8080/h2-console  
  - JDBC URL: `jdbc:h2:mem:incidentsdb`  
  - User: `sa` (sin contraseña)

### Ejecutar los tests (un solo comando)

- **Linux / macOS:**
  ```bash
  ./mvnw test
  ```
- **Windows:**
  ```powershell
  .\mvnw.cmd test
  ```

---

## 2. API REST

| Método | Ruta | Descripción | Códigos HTTP |
| --- | --- | --- | --- |
| `POST` | `/api/incidencias` | Crea una incidencia con estado inicial `ABIERTA` | `201 Created`, `400 Bad Request` |
| `GET` | `/api/incidencias` | Lista incidencias; admite filtro opcional `?estado=ABIERTA\|EN_CURSO\|CERRADA` | `200 OK`, `400 Bad Request` |
| `PATCH` | `/api/incidencias/{id}/estado` | Cambia el estado de una incidencia | `200 OK`, `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `GET` | `/api/usuarios` | Lista usuarios disponibles para el selector de asignación del formulario | `200 OK` |

### Ejemplos rápidos con `curl`

```bash
# Listar todas las incidencias
curl -s http://localhost:8080/api/incidencias

# Filtrar por estado
curl -s "http://localhost:8080/api/incidencias?estado=ABIERTA"

# Crear una incidencia (201 Created)
curl -i -X POST http://localhost:8080/api/incidencias \
  -H "Content-Type: application/json" \
  -d '{"title":"Error al imprimir nóminas","description":"Falla en Chrome","priority":"ALTA","assignedUserId":1}'

# Cambiar estado (200 OK)
curl -i -X PATCH http://localhost:8080/api/incidencias/1/estado \
  -H "Content-Type: application/json" \
  -d '{"status":"EN_CURSO"}'

# Intentar reabrir una incidencia CERRADA (409 Conflict)
curl -i -X PATCH http://localhost:8080/api/incidencias/5/estado \
  -H "Content-Type: application/json" \
  -d '{"status":"ABIERTA"}'
```

### Formato unificado de errores

Todos los errores (`400`, `404`, `409`, `500`) se devuelven con la misma estructura JSON (`ApiError`):

```json
{
  "timestamp": "2026-12-21T23:10:00.123Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed for request payload",
  "path": "/api/incidencias",
  "fieldErrors": [
    {
      "field": "title",
      "message": "Title is required"
    }
  ]
}
```

---

## 3. Estructura del proyecto

```text
src/
├── main/
│   ├── java/com/bdo/incidents/
│   │   ├── controller/   # IncidentController, UserController
│   │   ├── service/      # IncidentService, UserService (reglas de negocio y transacciones)
│   │   ├── repository/   # IncidentRepository, UserRepository (SQL explícito con JdbcClient)
│   │   ├── model/        # Incident, User, IncidentPriority, IncidentStatus
│   │   ├── dto/          # Java records de entrada/salida y ApiError
│   │   └── exception/    # Excepciones de dominio y GlobalExceptionHandler
│   └── resources/
│       ├── application.yml
│       ├── sql/init.sql  # Script SQL único (tablas, PKs, FK, CHECKs, índices y datos)
│       └── static/       # Frontend vanilla (index.html, styles.css, app.js)
└── test/
    └── java/com/bdo/incidents/
        ├── service/IncidentServiceTest.java           # Tests unitarios puros (JUnit 5 + Mockito)
        └── controller/IncidentApiIntegrationTest.java # Tests de integración ligera (MockMvc + H2)
```

---

## 4. Decisiones técnicas y alternativas descartadas

1. **Java 17 + Spring Boot 3.4.x + Maven Wrapper (`--release 17`)**
   - *Por qué:* Permite usar características modernas y claras de Java 17 (`record`, text blocks para SQL legible, `jakarta.validation`) y garantiza compilación estricta a bytecode Java 17 incluso si el equipo tiene una JDK superior. El wrapper permite arrancar sin instalar Maven.
   - *Descartado:* Java 11 con Spring Boot 2.7 (fuera de soporte OSS) y Gradle (innecesario para un proyecto compacto).

2. **`JdbcClient` (Spring JDBC) en lugar de Spring Data JPA / Hibernate**
   - *Por qué:* El enunciado solicita explícitamente un único script SQL y valora el buen uso de SQL. Con `JdbcClient` (API fluida de Spring 6.1 sobre `JdbcTemplate`) tenemos control total del SQL: un único `LEFT JOIN` para traer incidencia y usuario asignado en una sola consulta (sin riesgo de N+1 ni `LazyInitializationException`), parámetros nombrados contra SQL Injection y mapeo directo a `record`s inmutables.
   - *Descartado:* JPA/Hibernate añadiría complejidad accidental (proxies lazy, ciclo de vida de entidades, riesgo de desincronización entre anotaciones y el script SQL) para solo dos tablas.

3. **Un único script SQL (`src/main/resources/sql/init.sql`)**
   - *Por qué:* Cumple literalmente el requisito de un único script SQL con DDL, claves primarias/foránea (`ON DELETE SET NULL`), restricciones `CHECK`/`UNIQUE`/`NOT NULL`, índices sobre las columnas de filtro (`status`) y `JOIN` (`assigned_user_id`), más datos iniciales usando subconsultas por email para no depender de IDs hardcodeados ni desincronizar las secuencias identity.

4. **Idioma del código vs contrato HTTP**
   - *Por qué:* Todo el código (clases, métodos, tablas SQL, propiedades JSON, JS y commits) está en **inglés** siguiendo el estándar habitual de equipos de desarrollo, mientras que las etiquetas de la interfaz de usuario están en **español**. Se respetaron literalmente las rutas (`/api/incidencias`, `/api/incidencias/{id}/estado`), el parámetro `?estado` y los valores de dominio (`BAJA`/`MEDIA`/`ALTA`, `ABIERTA`/`EN_CURSO`/`CERRADA`) definidos en el enunciado para evitar fricciones al probar la API.

5. **Java `record`s y mapeo manual (sin Lombok ni MapStruct)**
   - *Por qué:* En un proyecto de este tamaño, los `record`s eliminan el boilerplate de getters/`equals`/`hashCode` de forma nativa sin depender de procesadores de anotaciones ni "magia" en tiempo de compilación.

6. **Regla de negocio de incidencias cerradas (`CERRADA` como estado terminal)**
   - *Por qué:* Cualquier petición `PATCH` sobre una incidencia ya `CERRADA` lanza `IncidentClosedException` y devuelve `409 Conflict`. La UI deshabilita el desplegable para guiar al usuario, pero la protección real vive siempre en la capa de servicio.

7. **Manejo global de errores con `@RestControllerAdvice` y DTO `ApiError`**
   - *Por qué:* Centraliza todas las excepciones de dominio, validaciones `jakarta.validation`, JSON/enums malformados y parámetros inválidos devolviendo siempre el mismo contrato JSON sin exponer trazas internas en errores `500`.
   - *Descartado:* `ProblemDetail` (RFC 9457) es una alternativa válida en Spring Boot 3, pero un `record` propio mantiene la respuesta más simple y predecible para el cliente JS.

8. **Frontend vanilla servido directamente por Spring Boot (`src/main/resources/static/`)**
   - *Por qué:* Cero dependencias externas, sin problemas de CORS y arranque completo con un solo comando. El renderizado en el DOM usa `document.createElement` y `textContent` (nunca `innerHTML` con datos de la API) para prevenir XSS.

9. **Tests unitarios + tests de integración ligera**
   - *Por qué:* `IncidentServiceTest` valida la lógica de negocio de forma aislada y ultrarrápida (JUnit 5 + Mockito, incluyendo el caso obligatorio de incidencia cerrada). `IncidentApiIntegrationTest` (`@SpringBootTest` + `MockMvc` + `@Transactional`) valida además que el script SQL arranca correctamente en H2, los códigos HTTP (`201`, `400`, `404`, `409`) y el formato JSON de error.

---

## 5. Qué ha quedado pendiente o mejoraría con más tiempo

- **Paginación y ordenación configurable** en `GET /api/incidencias` (`page`, `size`, `sort`) y filtros combinados (por prioridad, usuario asignado o búsqueda por texto).
- **Gestión de usuarios y seguridad:** autenticación y autorización con Spring Security (JWT u OAuth2/OIDC) para registrar quién crea o modifica cada incidencia.
- **Historial de auditoría:** tabla de transiciones de estado (`incident_history`) y campo `updated_at`.
- **Persistencia en producción:** migrar de H2 en memoria a PostgreSQL con perfiles Spring (`dev` / `prod`), migraciones versionadas con **Flyway** y contenedorización con `Dockerfile` multi-stage + `docker-compose.yml`.
- **Documentación OpenAPI / Swagger** (`springdoc-openapi`) y pruebas de contrato.
- **CI/CD y calidad de código:** pipeline en **Jenkins** (`Jenkinsfile` con etapas de build, test, cobertura **JaCoCo** y análisis estático con **SonarQube** + Quality Gate).

---

## 6. Uso de IA

Durante el desarrollo me apoyé en un asistente de IA como apoyo técnico en:
- Contraste de decisiones de arquitectura iniciales (comparativa `JdbcClient` vs JPA y diseño del contrato de errores).
- Agilización de código repetitivo (maquetación CSS base, boilerplate de casos de prueba con `MockMvc` y redacción estructurada de documentación).

Todas las decisiones de diseño, el esquema SQL, las consultas parametrizadas, las reglas de negocio, la gestión de excepciones y la verificación funcional fueron revisadas, ajustadas y entendidas íntegramente para asegurar un código minimalista, limpio y defendible.
