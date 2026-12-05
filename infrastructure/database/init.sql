-- Bootstrap per-service logical databases on initial PostgreSQL startup.
-- Each microservice owns its own Flyway migrations inside its service module.
CREATE DATABASE workpilot_identity;
CREATE DATABASE workpilot_workspace;
CREATE DATABASE workpilot_document;
CREATE DATABASE workpilot_workflow;
CREATE DATABASE workpilot_ai;
