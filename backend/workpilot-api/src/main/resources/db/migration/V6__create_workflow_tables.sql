-- Workflow schema tables for definitions, ordered steps, execution runs, step runs, and audit logs
CREATE TABLE IF NOT EXISTS workflow.workflow_definitions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    created_by UUID NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (workspace_id, name)
);

CREATE INDEX IF NOT EXISTS idx_workflow_definitions_workspace_created
    ON workflow.workflow_definitions(workspace_id, created_at DESC);

CREATE TABLE IF NOT EXISTS workflow.workflow_definition_steps (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id UUID NOT NULL REFERENCES workflow.workflow_definitions(id) ON DELETE CASCADE,
    step_order INT NOT NULL,
    name VARCHAR(150) NOT NULL,
    step_type VARCHAR(32) NOT NULL,
    required_role VARCHAR(32) NOT NULL DEFAULT 'MEMBER',
    config_prompt TEXT,
    UNIQUE (workflow_id, step_order)
);

CREATE TABLE IF NOT EXISTS workflow.workflow_runs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    workflow_id UUID NOT NULL REFERENCES workflow.workflow_definitions(id) ON DELETE CASCADE,
    workflow_name VARCHAR(150) NOT NULL,
    triggered_by UUID NOT NULL,
    document_id UUID,
    input_text TEXT,
    status VARCHAR(32) NOT NULL,
    current_step_order INT NOT NULL DEFAULT 0,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_workflow_runs_workspace_created
    ON workflow.workflow_runs(workspace_id, created_at DESC);

CREATE TABLE IF NOT EXISTS workflow.workflow_run_steps (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    run_id UUID NOT NULL REFERENCES workflow.workflow_runs(id) ON DELETE CASCADE,
    step_order INT NOT NULL,
    name VARCHAR(150) NOT NULL,
    step_type VARCHAR(32) NOT NULL,
    required_role VARCHAR(32) NOT NULL,
    config_prompt TEXT,
    status VARCHAR(32) NOT NULL,
    output_summary TEXT,
    acted_by UUID,
    action_comment TEXT,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    UNIQUE (run_id, step_order)
);

CREATE TABLE IF NOT EXISTS workflow.workflow_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    run_id UUID NOT NULL REFERENCES workflow.workflow_runs(id) ON DELETE CASCADE,
    step_order INT,
    actor_id UUID NOT NULL,
    action VARCHAR(64) NOT NULL,
    details TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_workflow_audit_logs_run_created
    ON workflow.workflow_audit_logs(run_id, created_at ASC);
