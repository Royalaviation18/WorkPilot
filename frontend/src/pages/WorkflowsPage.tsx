import { useCallback, useEffect, useState, type FormEvent } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Clock,
  GitBranch,
  History,
  Play,
  Plus,
  RefreshCw,
  Trash2,
  X,
  XCircle,
} from 'lucide-react';
import { getErrorMessage } from '../api/client';
import { documentsApi } from '../api/documents';
import { workflowsApi } from '../api/workflows';
import { useAuth } from '../auth/AuthContext';
import { AccountMenu } from '../components/AccountMenu';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { CustomSelect, type SelectOption } from '../components/CustomSelect';
import { useToast } from '../components/ToastProvider';
import type {
  DocumentItem,
  WorkflowDefinition,
  WorkflowRun,
  WorkflowRunStatus,
  WorkflowStepStatus,
  WorkflowStepType,
  WorkspaceRole,
} from '../types/api';
import { formatDateTime, hasRoleAtLeast } from '../utils/format';
import { useWorkspaceContext } from './WorkspaceLayout';

interface DraftStep {
  name: string;
  stepType: WorkflowStepType;
  requiredRole: WorkspaceRole;
  configPrompt: string;
}

const STEP_TYPE_OPTIONS: SelectOption<WorkflowStepType>[] = [
  { value: 'KNOWLEDGE_SEARCH', label: 'Knowledge search', description: 'Search workspace docs & gather context' },
  { value: 'APPROVAL', label: 'Approval gate', description: 'Pause until an authorized reviewer approves' },
  { value: 'ACTION_LOG', label: 'Action note', description: 'Record automated checklist completion' },
];

const APPROVAL_ROLE_OPTIONS: SelectOption<WorkspaceRole>[] = [
  { value: 'MEMBER', label: 'MEMBER+', description: 'Any member, admin, or owner can approve' },
  { value: 'ADMIN', label: 'ADMIN+', description: 'Workspace admins or owner must approve' },
  { value: 'OWNER', label: 'OWNER', description: 'Only workspace owner can approve' },
];

const STEP_TYPE_LABELS: Record<WorkflowStepType, string> = {
  KNOWLEDGE_SEARCH: 'Knowledge search',
  APPROVAL: 'Approval gate',
  ACTION_LOG: 'Action note',
};

const RUN_STATUS_CLASS: Record<WorkflowRunStatus, string> = {
  PENDING: 'badge-status-uploaded',
  RUNNING: 'badge-status-processing',
  WAITING_APPROVAL: 'badge-status-processing',
  COMPLETED: 'badge-status-indexed',
  REJECTED: 'badge-status-failed',
  FAILED: 'badge-status-failed',
  CANCELLED: 'badge-neutral',
};

const STEP_STATUS_CLASS: Record<WorkflowStepStatus, string> = {
  PENDING: 'badge-neutral',
  RUNNING: 'badge-status-processing',
  WAITING_APPROVAL: 'badge-status-processing',
  COMPLETED: 'badge-status-indexed',
  REJECTED: 'badge-status-failed',
  FAILED: 'badge-status-failed',
  SKIPPED: 'badge-neutral',
};

function createEmptyStep(): DraftStep {
  return { name: '', stepType: 'KNOWLEDGE_SEARCH', requiredRole: 'ADMIN', configPrompt: '' };
}

export function WorkflowsPage() {
  const { workspace } = useWorkspaceContext();
  const { user } = useAuth();
  const { notify } = useToast();

  const [definitions, setDefinitions] = useState<WorkflowDefinition[]>([]);
  const [runs, setRuns] = useState<WorkflowRun[]>([]);
  const [documents, setDocuments] = useState<DocumentItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [showBuilder, setShowBuilder] = useState(false);
  const [workflowName, setWorkflowName] = useState('');
  const [workflowDesc, setWorkflowDesc] = useState('');
  const [draftSteps, setDraftSteps] = useState<DraftStep[]>([createEmptyStep()]);
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  const [runTarget, setRunTarget] = useState<WorkflowDefinition | null>(null);
  const [runDocId, setRunDocId] = useState('');
  const [runInputText, setRunInputText] = useState('');
  const [startingRun, setStartingRun] = useState(false);

  const [deleteTarget, setDeleteTarget] = useState<WorkflowDefinition | null>(null);
  const [deleting, setDeleting] = useState(false);

  const [decisionComments, setDecisionComments] = useState<Record<string, string>>({});
  const [actingKey, setActingKey] = useState<string | null>(null);
  const [openAuditLogs, setOpenAuditLogs] = useState<Record<string, boolean>>({});

  const canBuildOrRun = hasRoleAtLeast(workspace.role, 'MEMBER');
  const isAdminOrOwner = hasRoleAtLeast(workspace.role, 'ADMIN');

  const loadAll = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setLoadError(null);
      try {
        const [defs, runList, docs] = await Promise.all([
          workflowsApi.listDefinitions(workspace.id, signal),
          workflowsApi.listRuns(workspace.id, signal),
          documentsApi.list(workspace.id, signal),
        ]);
        setDefinitions(defs);
        setRuns(runList);
        setDocuments(docs);
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') return;
        setLoadError(getErrorMessage(error));
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [workspace.id]
  );

  useEffect(() => {
    const controller = new AbortController();
    loadAll(controller.signal);
    return () => controller.abort();
  }, [loadAll]);

  const applyReviewPreset = () => {
    setWorkflowName('Document Review & Sign-off');
    setWorkflowDesc('Retrieve relevant workspace knowledge, pause for team approval, and log completion.');
    setDraftSteps([
      {
        name: 'Gather document context',
        stepType: 'KNOWLEDGE_SEARCH',
        requiredRole: 'MEMBER',
        configPrompt: 'architecture overview requirements',
      },
      {
        name: 'Reviewer approval',
        stepType: 'APPROVAL',
        requiredRole: 'ADMIN',
        configPrompt: 'Verify accuracy and completeness before publishing',
      },
      {
        name: 'Record sign-off',
        stepType: 'ACTION_LOG',
        requiredRole: 'MEMBER',
        configPrompt: 'Document review approved and logged',
      },
    ]);
    setCreateError(null);
  };

  const handleCreateWorkflow = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setCreateError(null);

    if (workflowName.trim().length < 2) {
      setCreateError('Workflow name must be at least 2 characters.');
      return;
    }
    if (draftSteps.some((s) => s.name.trim().length < 2)) {
      setCreateError('Every step must have a name (at least 2 characters).');
      return;
    }

    setCreating(true);
    try {
      const created = await workflowsApi.createDefinition(workspace.id, {
        name: workflowName.trim(),
        description: workflowDesc.trim() || undefined,
        steps: draftSteps.map((step) => ({
          name: step.name.trim(),
          stepType: step.stepType,
          requiredRole: step.stepType === 'APPROVAL' ? step.requiredRole : 'MEMBER',
          configPrompt: step.configPrompt.trim() || undefined,
        })),
      });
      setDefinitions((prev) => [created, ...prev]);
      setShowBuilder(false);
      setWorkflowName('');
      setWorkflowDesc('');
      setDraftSteps([createEmptyStep()]);
      notify('success', `Created workflow "${created.name}".`);
    } catch (error) {
      setCreateError(getErrorMessage(error));
    } finally {
      setCreating(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await workflowsApi.deleteDefinition(workspace.id, deleteTarget.id);
      setDefinitions((prev) => prev.filter((item) => item.id !== deleteTarget.id));
      setRuns((prev) => prev.filter((run) => run.workflowId !== deleteTarget.id));
      notify('success', `Deleted workflow "${deleteTarget.name}".`);
      setDeleteTarget(null);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setDeleting(false);
    }
  };

  const handleStartRun = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!runTarget) return;

    setStartingRun(true);
    try {
      const started = await workflowsApi.startRun(workspace.id, runTarget.id, {
        documentId: runDocId || undefined,
        inputText: runInputText.trim() || undefined,
      });
      setRuns((prev) => [started, ...prev]);
      setRunTarget(null);
      setRunDocId('');
      setRunInputText('');
      notify('success', `Started "${started.workflowName}" (${started.status}).`);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setStartingRun(false);
    }
  };

  const handleDecision = async (
    runId: string,
    stepOrder: number,
    decision: 'APPROVE' | 'REJECT'
  ) => {
    const key = `${runId}:${stepOrder}`;
    setActingKey(key);
    try {
      const updated = await workflowsApi.decideStep(workspace.id, runId, stepOrder, {
        decision,
        comment: decisionComments[key]?.trim() || undefined,
      });
      setRuns((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
      setDecisionComments((prev) => {
        const next = { ...prev };
        delete next[key];
        return next;
      });
      notify('success', decision === 'APPROVE' ? 'Step approved.' : 'Step rejected.');
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setActingKey(null);
    }
  };

  const handleCancelRun = async (runId: string) => {
    setActingKey(`cancel:${runId}`);
    try {
      const updated = await workflowsApi.cancelRun(workspace.id, runId);
      setRuns((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
      notify('info', 'Workflow run cancelled.');
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setActingKey(null);
    }
  };

  const documentOptions: SelectOption<string>[] = [
    { value: '', label: 'None (workspace-wide)' },
    ...documents.map((doc) => ({
      value: doc.id,
      label: doc.originalFilename,
      meta: doc.status,
    })),
  ];

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{workspace.name} — Workflows</h1>
          <p className="text-muted">
            Automate workspace knowledge checks, human approvals, and step-by-step audit trails.
          </p>
        </div>
        <div className="page-header-actions">
          {canBuildOrRun && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => setShowBuilder((prev) => !prev)}
            >
              {showBuilder ? <X size={15} /> : <Plus size={15} />}
              {showBuilder ? 'Close Builder' : 'New Workflow'}
            </button>
          )}
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => loadAll()}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} />
            Refresh
          </button>
          <AccountMenu />
        </div>
      </div>

      {loadError && (
        <div className="alert alert-error" role="alert">
          <AlertCircle size={17} />
          <span>{loadError}</span>
        </div>
      )}

      {showBuilder && canBuildOrRun && (
        <section className="card">
          <div className="card-header">
            <h2>Create Workflow Template</h2>
            <button type="button" className="btn btn-secondary btn-sm" onClick={applyReviewPreset}>
              Use preset: Doc Review
            </button>
          </div>

          {createError && (
            <div className="alert alert-error" role="alert">
              <AlertCircle size={17} />
              <span>{createError}</span>
            </div>
          )}

          <form className="stack-form" onSubmit={handleCreateWorkflow}>
            <div className="two-col-grid">
              <div className="field">
                <label htmlFor="workflow-name">Workflow name</label>
                <input
                  id="workflow-name"
                  type="text"
                  className="input"
                  value={workflowName}
                  onChange={(e) => setWorkflowName(e.target.value)}
                  placeholder="e.g. Architecture Review"
                  disabled={creating}
                />
              </div>
              <div className="field">
                <label htmlFor="workflow-desc">Description (optional)</label>
                <input
                  id="workflow-desc"
                  type="text"
                  className="input"
                  value={workflowDesc}
                  onChange={(e) => setWorkflowDesc(e.target.value)}
                  placeholder="What does this workflow accomplish?"
                  disabled={creating}
                />
              </div>
            </div>

            <div className="workflow-builder-steps">
              <div className="card-header">
                <h3>Ordered Steps</h3>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={creating || draftSteps.length >= 15}
                  onClick={() => setDraftSteps((prev) => [...prev, createEmptyStep()])}
                >
                  <Plus size={14} />
                  Add step
                </button>
              </div>

              {draftSteps.map((step, index) => (
                <div key={index} className="workflow-draft-step">
                  <div className="workflow-draft-step-head">
                    <span className="badge badge-neutral">Step {index + 1}</span>
                    {draftSteps.length > 1 && (
                      <button
                        type="button"
                        className="btn btn-danger-ghost btn-sm"
                        onClick={() =>
                          setDraftSteps((prev) => prev.filter((_, i) => i !== index))
                        }
                      >
                        <Trash2 size={13} />
                        Remove
                      </button>
                    )}
                  </div>

                  <div className="workflow-draft-grid">
                    <div className="field">
                      <label>Step name</label>
                      <input
                        type="text"
                        className="input"
                        value={step.name}
                        onChange={(e) =>
                          setDraftSteps((prev) =>
                            prev.map((item, i) =>
                              i === index ? { ...item, name: e.target.value } : item
                            )
                          )
                        }
                        placeholder="e.g. Lead sign-off"
                        disabled={creating}
                      />
                    </div>

                    <div className="field">
                      <label>Type</label>
                      <CustomSelect
                        value={step.stepType}
                        options={STEP_TYPE_OPTIONS}
                        disabled={creating}
                        onChange={(nextType) =>
                          setDraftSteps((prev) =>
                            prev.map((item, i) =>
                              i === index ? { ...item, stepType: nextType } : item
                            )
                          )
                        }
                      />
                    </div>

                    {step.stepType === 'APPROVAL' && (
                      <div className="field">
                        <label>Approver role</label>
                        <CustomSelect
                          value={step.requiredRole}
                          options={APPROVAL_ROLE_OPTIONS}
                          disabled={creating}
                          onChange={(nextRole) =>
                            setDraftSteps((prev) =>
                              prev.map((item, i) =>
                                i === index ? { ...item, requiredRole: nextRole } : item
                              )
                            )
                          }
                        />
                      </div>
                    )}
                  </div>

                  <div className="field">
                    <label>
                      {step.stepType === 'KNOWLEDGE_SEARCH'
                        ? 'Default search query (optional)'
                        : 'Instructions / prompt (optional)'}
                    </label>
                    <input
                      type="text"
                      className="input"
                      value={step.configPrompt}
                      onChange={(e) =>
                        setDraftSteps((prev) =>
                          prev.map((item, i) =>
                            i === index ? { ...item, configPrompt: e.target.value } : item
                          )
                        )
                      }
                      placeholder={
                        step.stepType === 'KNOWLEDGE_SEARCH'
                          ? 'Default query if none is supplied when starting a run'
                          : 'Guidance for reviewers or completion note'
                      }
                      disabled={creating}
                    />
                  </div>
                </div>
              ))}
            </div>

            <div className="modal-actions">
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => setShowBuilder(false)}
                disabled={creating}
              >
                Cancel
              </button>
              <button type="submit" className="btn btn-primary" disabled={creating}>
                <GitBranch size={15} />
                {creating ? 'Creating…' : 'Create Workflow'}
              </button>
            </div>
          </form>
        </section>
      )}

      <section className="card">
        <div className="card-header">
          <div className="header-with-count">
            <h2>Workflow Templates</h2>
            <span className="badge badge-neutral">{definitions.length}</span>
          </div>
        </div>

        {loading ? (
          <div className="skeleton-list" aria-busy="true">
            <div className="skeleton-row" />
          </div>
        ) : definitions.length === 0 ? (
          <div className="empty-state">
            <GitBranch size={28} />
            <p>
              No workflows defined yet.{' '}
              {canBuildOrRun && 'Click "New Workflow" above to create your first pipeline.'}
            </p>
          </div>
        ) : (
          <div className="workflow-template-list">
            {definitions.map((def) => {
              const canDelete = isAdminOrOwner || (canBuildOrRun && def.createdBy === user?.id);
              return (
                <article key={def.id} className="workflow-template-card">
                  <div className="workflow-template-head">
                    <div>
                      <strong className="workflow-template-title">{def.name}</strong>
                      {def.description && <p className="text-muted">{def.description}</p>}
                    </div>
                    <div className="row-actions">
                      {canBuildOrRun && (
                        <button
                          type="button"
                          className="btn btn-primary btn-sm"
                          onClick={() => {
                            setRunTarget(def);
                            setRunDocId('');
                            setRunInputText('');
                          }}
                        >
                          <Play size={14} />
                          Run
                        </button>
                      )}
                      {canDelete && (
                        <button
                          type="button"
                          className="btn btn-danger-ghost btn-sm"
                          onClick={() => setDeleteTarget(def)}
                          aria-label={`Delete ${def.name}`}
                        >
                          <Trash2 size={14} />
                        </button>
                      )}
                    </div>
                  </div>
                  <div className="workflow-step-chips">
                    {def.steps.map((step) => (
                      <span key={step.id} className="badge badge-neutral">
                        {step.stepOrder}. {step.name} ({STEP_TYPE_LABELS[step.stepType]}
                        {step.stepType === 'APPROVAL' ? ` · ${step.requiredRole}+` : ''})
                      </span>
                    ))}
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>

      <section className="card">
        <div className="card-header">
          <div className="header-with-count">
            <h2>Runs &amp; Approvals</h2>
            <span className="badge badge-neutral">{runs.length}</span>
          </div>
        </div>

        {loading ? (
          <div className="skeleton-list" aria-busy="true">
            <div className="skeleton-row" />
          </div>
        ) : runs.length === 0 ? (
          <div className="empty-state">
            <Clock size={28} />
            <p>No workflow runs yet. Trigger a workflow template above to inspect execution here.</p>
          </div>
        ) : (
          <div className="workflow-run-list">
            {runs.map((run) => {
              const canCancel =
                (run.status === 'WAITING_APPROVAL' ||
                  run.status === 'RUNNING' ||
                  run.status === 'PENDING') &&
                (isAdminOrOwner || (canBuildOrRun && run.triggeredBy === user?.id));
              const auditOpen = Boolean(openAuditLogs[run.id]);

              return (
                <article key={run.id} className="workflow-run-card">
                  <div className="workflow-run-head">
                    <div>
                      <div className="workflow-run-title-row">
                        <strong>{run.workflowName}</strong>
                        <span className={`badge ${RUN_STATUS_CLASS[run.status]}`}>
                          {run.status.replace('_', ' ')}
                        </span>
                      </div>
                      <span className="text-muted">
                        Started by {run.triggeredByName ?? 'Workspace member'} ·{' '}
                        {formatDateTime(run.createdAt)}
                        {run.inputText ? ` · Context: "${run.inputText}"` : ''}
                      </span>
                    </div>

                    <div className="row-actions">
                      {canCancel && (
                        <button
                          type="button"
                          className="btn btn-danger-ghost btn-sm"
                          disabled={actingKey === `cancel:${run.id}`}
                          onClick={() => handleCancelRun(run.id)}
                        >
                          Cancel run
                        </button>
                      )}
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        onClick={() =>
                          setOpenAuditLogs((prev) => ({ ...prev, [run.id]: !prev[run.id] }))
                        }
                      >
                        <History size={14} />
                        Audit ({run.auditLogs.length})
                        {auditOpen ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
                      </button>
                    </div>
                  </div>

                  <div className="workflow-run-steps">
                    {run.steps.map((step) => {
                      const decisionKey = `${run.id}:${step.stepOrder}`;
                      const awaitingMyApproval =
                        run.status === 'WAITING_APPROVAL' &&
                        step.status === 'WAITING_APPROVAL' &&
                        hasRoleAtLeast(workspace.role, step.requiredRole);

                      return (
                        <div key={step.id} className="workflow-run-step">
                          <div className="workflow-run-step-head">
                            <div className="workflow-run-step-title">
                              <span className="badge badge-neutral">#{step.stepOrder}</span>
                              <strong>{step.name}</strong>
                              <span className="text-muted">
                                ({STEP_TYPE_LABELS[step.stepType]})
                              </span>
                            </div>
                            <span className={`badge ${STEP_STATUS_CLASS[step.status]}`}>
                              {step.status.replace('_', ' ')}
                            </span>
                          </div>

                          {step.outputSummary && (
                            <p className="workflow-step-output">{step.outputSummary}</p>
                          )}

                          {step.status === 'WAITING_APPROVAL' && !awaitingMyApproval && (
                            <p className="text-muted">
                              Waiting for a workspace {step.requiredRole}+ member to approve.
                            </p>
                          )}

                          {awaitingMyApproval && (
                            <div className="workflow-approval-box">
                              <input
                                type="text"
                                className="input"
                                value={decisionComments[decisionKey] ?? ''}
                                onChange={(e) =>
                                  setDecisionComments((prev) => ({
                                    ...prev,
                                    [decisionKey]: e.target.value,
                                  }))
                                }
                                placeholder="Optional approval or rejection note…"
                                disabled={actingKey === decisionKey}
                              />
                              <div className="row-actions">
                                <button
                                  type="button"
                                  className="btn btn-primary btn-sm"
                                  disabled={actingKey === decisionKey}
                                  onClick={() => handleDecision(run.id, step.stepOrder, 'APPROVE')}
                                >
                                  <CheckCircle2 size={14} />
                                  Approve
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-danger-ghost btn-sm"
                                  disabled={actingKey === decisionKey}
                                  onClick={() => handleDecision(run.id, step.stepOrder, 'REJECT')}
                                >
                                  <XCircle size={14} />
                                  Reject
                                </button>
                              </div>
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>

                  {auditOpen && (
                    <div className="workflow-audit-box">
                      {run.auditLogs.map((entry) => (
                        <div key={entry.id} className="workflow-audit-row">
                          <span className="badge badge-neutral">{entry.action}</span>
                          <span>{entry.details}</span>
                          <span className="text-muted">
                            — {entry.actorName ?? 'Member'} · {formatDateTime(entry.createdAt)}
                          </span>
                        </div>
                      ))}
                    </div>
                  )}
                </article>
              );
            })}
          </div>
        )}
      </section>

      {runTarget && (
        <div
          className="modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="start-run-title"
        >
          <div className="card modal-card">
            <div className="modal-header">
              <h2 id="start-run-title">Run “{runTarget.name}”</h2>
              <button
                type="button"
                className="icon-btn"
                onClick={() => setRunTarget(null)}
                aria-label="Close"
              >
                <X size={18} />
              </button>
            </div>

            <form className="stack-form" onSubmit={handleStartRun}>
              <div className="field">
                <label htmlFor="run-doc-select">Link workspace document (optional)</label>
                <CustomSelect
                  id="run-doc-select"
                  value={runDocId}
                  options={documentOptions}
                  disabled={startingRun}
                  onChange={setRunDocId}
                />
              </div>

              <div className="field">
                <label htmlFor="run-input-text">Context or search query (optional)</label>
                <input
                  id="run-input-text"
                  type="text"
                  className="input"
                  value={runInputText}
                  onChange={(e) => setRunInputText(e.target.value)}
                  placeholder="e.g. Spring Boot experience or release notes"
                  disabled={startingRun}
                />
              </div>

              <div className="modal-actions">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setRunTarget(null)}
                  disabled={startingRun}
                >
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={startingRun}>
                  <Play size={14} />
                  {startingRun ? 'Running…' : 'Start Run'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={deleteTarget !== null}
        title="Delete workflow?"
        description={
          deleteTarget
            ? `This deletes "${deleteTarget.name}" and its execution history from this workspace.`
            : ''
        }
        confirmLabel="Delete workflow"
        busy={deleting}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />
    </>
  );
}
