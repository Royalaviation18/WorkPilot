# WorkPilot

AI-powered Workflow & Knowledge Management Platform — built with **Java 21**, **Spring Boot**, **Spring Cloud Gateway**, **Apache Kafka**, **PostgreSQL + pgvector**, **Redis**, **MinIO**, and **Spring AI** (RAG, MCP, Agents).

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
