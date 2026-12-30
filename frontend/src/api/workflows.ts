import type {
  CreateWorkflowPayload,
  StartWorkflowRunPayload,
  StepDecisionPayload,
  WorkflowDefinition,
  WorkflowRun,
} from '../types/api';
import { apiClient } from './client';

export const workflowsApi = {
  listDefinitions(workspaceId: string, signal?: AbortSignal): Promise<WorkflowDefinition[]> {
    return apiClient.requestJson<WorkflowDefinition[]>(
      `/api/v1/workspaces/${workspaceId}/workflows`,
      { method: 'GET', signal }
    );
  },

  createDefinition(
    workspaceId: string,
    payload: CreateWorkflowPayload
  ): Promise<WorkflowDefinition> {
    return apiClient.requestJson<WorkflowDefinition>(
      `/api/v1/workspaces/${workspaceId}/workflows`,
      { method: 'POST', body: JSON.stringify(payload) }
    );
  },

  deleteDefinition(workspaceId: string, workflowId: string): Promise<void> {
    return apiClient.requestJson<void>(
      `/api/v1/workspaces/${workspaceId}/workflows/${workflowId}`,
      { method: 'DELETE' }
    );
  },

  startRun(
    workspaceId: string,
    workflowId: string,
    payload: StartWorkflowRunPayload
  ): Promise<WorkflowRun> {
    return apiClient.requestJson<WorkflowRun>(
      `/api/v1/workspaces/${workspaceId}/workflows/${workflowId}/runs`,
      { method: 'POST', body: JSON.stringify(payload) }
    );
  },

  listRuns(workspaceId: string, signal?: AbortSignal): Promise<WorkflowRun[]> {
    return apiClient.requestJson<WorkflowRun[]>(
      `/api/v1/workspaces/${workspaceId}/workflows/runs`,
      { method: 'GET', signal }
    );
  },

  decideStep(
    workspaceId: string,
    runId: string,
    stepOrder: number,
    payload: StepDecisionPayload
  ): Promise<WorkflowRun> {
    return apiClient.requestJson<WorkflowRun>(
      `/api/v1/workspaces/${workspaceId}/workflows/runs/${runId}/steps/${stepOrder}/decision`,
      { method: 'POST', body: JSON.stringify(payload) }
    );
  },

  cancelRun(workspaceId: string, runId: string): Promise<WorkflowRun> {
    return apiClient.requestJson<WorkflowRun>(
      `/api/v1/workspaces/${workspaceId}/workflows/runs/${runId}/cancel`,
      { method: 'POST' }
    );
  },
};
