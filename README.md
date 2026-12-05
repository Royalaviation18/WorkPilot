# WorkPilot

AI-powered Workflow & Knowledge Management Platform — built with **Java 21**, **Spring Boot**, **Spring Cloud Gateway**, **Apache Kafka**, **PostgreSQL + pgvector**, **Redis**, **MinIO**, and **Spring AI** (RAG, MCP, Agents).

## Repository Structure

```text
WorkPilot/
├── backend/
│   ├── pom.xml                  # Parent & aggregator Maven POM
│   ├── common-events/           # Shared versioned domain event contracts
│   ├── api-gateway/             # Port 8080 - Routing, rate limiting, auth
│   ├── identity-service/        # Port 8081 - OAuth2/OIDC, JWT, RBAC, users
│   ├── workspace-service/       # Port 8082 - Multi-tenancy, teams, permissions
│   ├── document-service/        # Port 8083 - File upload, metadata, ingestion
│   ├── workflow-service/        # Port 8084 - Workflow definitions & execution state
│   └── ai-orchestrator/         # Port 8085 - RAG, MCP tools, agent orchestration
├── workers/
│   ├── document-worker/         # Port 8086 - Extraction, chunking, embeddings
│   └── ai-execution-worker/     # Port 8087 - Async agent runs & report generation
├── frontend/                    # React web application
├── infrastructure/
│   ├── docker/                  # Container definitions
│   ├── monitoring/              # Prometheus scrape configuration
│   └── database/                # PostgreSQL service database bootstrap
├── docs/                        # SRS, HLD, LLD, ER diagrams, API contracts
├── docker-compose.yml
├── .gitignore
└── README.md
```

## Roadmap

1. **Milestone 1 — Foundation:** Service skeletons, OAuth2/JWT, workspaces, per-service Flyway schemas, document & workflow APIs.
2. **Milestone 2 — Distributed Backend:** Kafka event backbone, workers, consumer groups, retries, DLQ, transactional outbox, Redis caching.
3. **Milestone 3 — AI Intelligence:** Spring AI, `pgvector` embeddings, RAG pipeline, MCP tool integrations, agent orchestration with human approval.
4. **Milestone 4 — Production Engineering:** Prometheus & Grafana, OpenTelemetry, load testing, CI/CD.

## Local Setup

### Prerequisites
- **Java 21 JDK**
- **Maven 3.9+**
- **Docker & Docker Compose**

### Start Infrastructure
```bash
docker compose up -d
```

### Build All Modules (Services + Workers)
```bash
cd backend
mvn test-compile
```
