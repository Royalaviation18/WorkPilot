-- Bootstrap logical databases on initial PostgreSQL startup.
-- workpilot: active modular monolith DB (uses per-module schemas via Flyway).
-- workpilot_*: target per-service databases for microservice extraction.
CREATE DATABASE workpilot;
CREATE DATABASE workpilot_identity;
CREATE DATABASE workpilot_workspace;
CREATE DATABASE workpilot_document;
CREATE DATABASE workpilot_workflow;
CREATE DATABASE workpilot_ai;
