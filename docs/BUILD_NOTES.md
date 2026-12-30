# WorkPilot — Build Steps & Key Terms

A living reference of what we have built step by step and the important engineering/Spring Boot terms used along the way.

---

## 1. Implementation Progress (Crisp Summary)

### Step 0 — Repo, Toolchain & Local Infrastructure
- **Architecture:** Modular monolith in `backend/workpilot-api` (**Java 21**, **Spring Boot 3.5.16**) inside a Maven multi-module reactor (`workpilot-parent`, `common-events`, `workpilot-api`, with future service/worker skeletons parked).
- **Docker Infrastructure (`docker-compose.yml`):**
  - `workpilot-postgres` (`pgvector/pgvector:pg16`, port `5432`)
  - `workpilot-redis` (`redis:7-alpine`, port `6379`)
  - `workpilot-storage` (**RustFS** S3-compatible object storage: S3 API on `9000`, Web Console on `9001`)
- **Flyway `V1__init.sql`:** Enabled `pgcrypto` + `vector` (`pgvector`) extensions and created per-module PostgreSQL schemas (`identity`, `workspace`, `document`, `knowledge`, `workflow`).

### Step 1 — Shared Core (`common`)
- `BaseAuditEntity`: Shared `UUID` primary key + automatic `created_at` / `updated_at` timestamps.
- `SecurityConfig`: Stateless HTTP security validating `Authorization: Bearer <jwt>` tokens via Spring OAuth2 Resource Server, `BCryptPasswordEncoder`, and CORS rules for `localhost:5173`.
- `GlobalExceptionHandler`: Converts validation, auth, upload-size (`413`), missing-route (`404`), and unexpected errors into standard **RFC 7807 `ProblemDetail`** JSON responses.
- `HealthController`: Smoke check at `GET /api/v1/health`.

### Step 2 — Identity & Authentication (`identity`, `V2`)
- **Tables:** `identity.users`, `identity.refresh_tokens`.
- **Endpoints:** `POST /api/v1/auth/register`, `login`, `refresh`, `logout`, and `GET /api/v1/users/me`.
- **How it works:** Issues short-lived **JWT access tokens** (15 min) paired with opaque **rotating refresh tokens** (7 days, stored hashed/tracked in Postgres so compromised/used tokens can be revoked).

### Step 3 — Workspaces & RBAC (`workspace`, `V3`)
- **Tables:** `workspace.workspaces`, `workspace.workspace_members`.
- **Endpoints:** `POST/GET /api/v1/workspaces`, `GET /workspaces/{id}`, and member CRUD (`/members`).
- **RBAC:** `WorkspaceAccessService` enforces role hierarchy (`OWNER > ADMIN > MEMBER > VIEWER`) on every workspace-scoped call.

### Step 4 — Document Storage (`document`, `V4`)
- **Table:** `document.documents` (metadata, size, SHA-256 checksum, bucket, key, `status`).
- **Endpoints:** `POST` upload, `GET` list, `GET /{documentId}`, `GET /{documentId}/download`, `DELETE /{documentId}` under `/api/v1/workspaces/{workspaceId}/documents`.
- **Storage Flow:** Validates extension/content-type, uploads file bytes to RustFS (`workpilot-documents` bucket under `workspaces/{workspaceId}/documents/{uuid}/{filename}`) via AWS SDK v2 `S3Client`, saves metadata in Postgres, and emits `DocumentUploadedEvent`.

### Step 5 — Frontend Web App (`frontend/`)
- **Stack:** **React 19 + TypeScript + Vite 7 + React Router 7**.
- **Built UI:** Public landing & interactive Features pages, login/register flow, workspace switcher, document drag-and-drop manager (upload/filter/download/delete), member role management, unified `BrandMark` & favicon, and single-flight automatic JWT refresh in `api/client.ts`.

### Next Planned — Knowledge & Document Ingestion (`knowledge`)
- **Goal:** Listen to `DocumentUploadedEvent` asynchronously after commit, extract text from PDF/DOCX/TXT/MD, split into overlapping chunks, store chunks + `pgvector` embeddings in PostgreSQL, transition document status `UPLOADED → PROCESSING → INDEXED` (or `FAILED`), and add workspace search / optional AI Q&A + a **Knowledge** sidebar tab.

---

## 2. Important Terms & Concepts

### Architecture, Infrastructure & AI
- **Modular Monolith:** One deployable Spring Boot app (`workpilot-api`) split into strict packages/schemas (`identity`, `workspace`, `document`, `knowledge`, `workflow`) so modules stay decoupled and can become separate microservices later.
- **Flyway:** Versioned SQL database migrations (`V1__...`, `V2__...`) that run automatically on startup and keep Postgres schema state reproducible.
- **PostgreSQL Schemas:** Logical namespaces (`identity.*`, `workspace.*`, `document.*`) inside one database so each module owns its own tables cleanly.
- **RustFS:** Open-source, S3-compatible object storage server (used locally in place of MinIO). The backend talks to it via the standard AWS SDK v2 (`S3Client`), so switching to Cloudflare R2 or AWS S3 in production only changes env vars.
- **`pgvector`:** PostgreSQL extension adding a native `vector` column type and similarity search operators so relational data and AI embeddings live in one database.
- **Chunking:** Splitting long documents into small overlapping paragraphs (~500–800 chars) before indexing/embedding so search results stay accurate and fit LLM context limits.
- **Embeddings:** Numeric vectors capturing the semantic *meaning* of text (so searching works by concept, not just exact keyword match).
- **RAG (Retrieval-Augmented Generation):** Finding relevant document chunks first (`pgvector` / search) and passing them to an LLM to answer with citations.
- **Domain Event (`DocumentUploadedEvent`):** An event emitted after a state change (like saving an upload) so downstream work (ingestion) runs decoupled from the HTTP request.

### Security & Web APIs
- **JWT (JSON Web Token):** Signed stateless access token sent in `Authorization: Bearer <token>` so the server verifies identity without server-side session storage.
- **Refresh Token (`RefreshTokenRequest`):** Long-lived token sent to `/api/v1/auth/refresh` to mint a fresh short-lived access token when the current JWT expires.
- **BCrypt:** Adaptive one-way password hashing algorithm with per-password salt.
- **RBAC (Role-Based Access Control):** Restricting actions by role (`OWNER > ADMIN > MEMBER > VIEWER`).
- **CORS:** Browser security headers configured in `SecurityConfig` allowing the frontend (`localhost:5173`) to call the API (`localhost:8080`).
- **RFC 7807 (`ProblemDetail`):** Standard JSON error response shape (`status`, `title`, `detail`, `errors`).

### Java & Spring Boot Annotations
- **Annotations (`@Name`):** Metadata markers attached to classes, methods, or fields that tell Spring, JPA, or Jakarta Validation how to wire or enforce behavior at compile/runtime.
- **`@SpringBootApplication`:** Entry-point annotation combining auto-configuration and component scanning.
- **`@RestController` / `@RequestMapping`:** Marks an HTTP API controller whose return values serialize directly to JSON.
- **`@Service`:** Marks business-logic classes managed as Spring beans.
- **`@Transactional`:** Wraps a method in a database transaction (commits all DB writes together or rolls back on error).
- **`@MappedSuperclass` / `@Entity`:** Maps Java classes to JPA persistence (`BaseAuditEntity` shares common columns across entities without its own table).
- **`@PrePersist` / `@PreUpdate`:** JPA lifecycle hooks that run automatically right before inserting (`createdAt`/`updatedAt`) or updating (`updatedAt`) a row.
- **`@Valid` / `@NotBlank`:** Jakarta Bean Validation triggers (`@Valid` runs checks on request DTOs; `@NotBlank` rejects `null`, `""`, or whitespace-only strings).
- **`@AuthenticationPrincipal Jwt`:** Injects the verified JWT claims (such as `sub` user ID) directly into a controller method parameter.
- **`@Async` & `@TransactionalEventListener(phase = AFTER_COMMIT)`** *(for `knowledge`)*: Runs an event listener on a background thread **only after** the triggering DB transaction has committed, avoiding race conditions.
