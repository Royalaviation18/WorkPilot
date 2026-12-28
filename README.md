# WorkPilot

AI-powered Workflow & Knowledge Management Platform — built with **Java 21**, **Spring Boot 3.5**, **PostgreSQL + pgvector**, **Redis**, **RustFS (S3-compatible)**, and **React 19 + TypeScript**.

## Current Capabilities

- **Identity & Auth (`identity`)**: Registration, login, rotating refresh tokens, logout, and JWT resource-server protection (`/api/v1/auth/*`, `/api/v1/users/me`).
- **Workspaces & RBAC (`workspace`)**: Workspace creation/management and role-based member access (`OWNER`, `ADMIN`, `MEMBER`, `VIEWER`) under `/api/v1/workspaces`.
- **Document Storage (`document`)**: Workspace-scoped multipart upload (up to `25MB`), listing, download, and deletion backed by PostgreSQL (`document.documents`) and RustFS S3 storage (`workpilot-documents`), publishing `DocumentUploadedEvent` domain events.
- **Web App (`frontend/`)**: React 19 + TypeScript + Vite interface with landing/features pages, authentication flow, workspace switcher, document manager, and member administration.

## Local Setup

### Prerequisites
- **Java 21 JDK**
- **Maven 3.9+**
- **Node.js 20+ & npm**
- **Docker & Docker Compose**

### 1. Start Infrastructure
```bash
docker compose up -d
```
This starts:
- **PostgreSQL + `pgvector`**: `localhost:5432` (database `workpilot`, user `workpilot`)
- **Redis**: `localhost:6379`
- **RustFS Object Storage**: S3 API on `http://localhost:9000`, Web Console on `http://localhost:9001` (dev credentials: `workpilot` / `workpilot_dev_password`, bucket: `workpilot-documents`)

### 2. Run the Backend (`workpilot-api`)
```bash
cd backend
mvn -pl common-events -am install -DskipTests
mvn -pl workpilot-api spring-boot:run
```
Backend API listens on `http://localhost:8080` (smoke check: `GET /api/v1/health`). Flyway applies schema migrations (`V1`–`V4`) automatically on startup.

### 3. Run the Frontend
```bash
cd frontend
npm install
npm run dev
```
Frontend listens on `http://localhost:5173`.

## Verification

### Backend Tests (`workpilot-api`)
```bash
cd backend
mvn -pl workpilot-api -am test
```

### Compile All Backend & Worker Modules
```bash
cd backend
mvn test-compile
```

### Frontend Tests & Build
```bash
cd frontend
npm test
npm run build
```
