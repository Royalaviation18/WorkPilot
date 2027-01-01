export type UserStatus = 'ACTIVE' | 'SUSPENDED';

export type WorkspaceRole = 'VIEWER' | 'MEMBER' | 'ADMIN' | 'OWNER';

export type DocumentStatus = 'UPLOADED' | 'PROCESSING' | 'INDEXED' | 'FAILED';

export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
  status: UserStatus;
  createdAt: string;
}

export interface AuthResponse {
  tokenType: string;
  accessToken: string;
  expiresInSeconds: number;
  refreshToken: string;
  user: UserProfile;
}

export interface RegisterPayload {
  email: string;
  fullName: string;
  password: string;
}

export interface LoginPayload {
  email: string;
  password: string;
}

export interface WorkspaceSummary {
  id: string;
  name: string;
  slug: string;
  role: WorkspaceRole;
  createdBy: string;
  createdAt: string;
}

export interface CreateWorkspacePayload {
  name: string;
  slug?: string;
}

export interface WorkspaceMember {
  userId: string;
  email: string | null;
  fullName: string | null;
  role: WorkspaceRole;
  joinedAt: string;
}

export interface AddWorkspaceMemberPayload {
  email: string;
  role: WorkspaceRole;
}

export interface DocumentItem {
  id: string;
  workspaceId: string;
  uploadedBy: string;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  checksumSha256: string;
  status: DocumentStatus;
  errorMessage: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ProblemDetailBody {
  status?: number;
  title?: string;
  detail?: string;
  errors?: Record<string, string>;
}

export interface KnowledgeSearchHit {
  chunkId: string;
  documentId: string;
  documentFilename: string;
  chunkIndex: number;
  content: string;
  snippet: string;
  score: number;
  matchType: 'HYBRID' | 'VECTOR' | 'FULL_TEXT' | 'KEYWORD' | string;
}

export interface KnowledgeSearchResponse {
  query: string;
  searchMode: string;
  totalHits: number;
  hits: KnowledgeSearchHit[];
}

export interface KnowledgeAskResponse {
  question: string;
  answer: string;
  aiGenerated: boolean;
  chatProvider: string;
  searchMode: string;
  citations: KnowledgeSearchHit[];
}

export interface KnowledgeStatsResponse {
  totalDocuments: number;
  indexedDocuments: number;
  processingDocuments: number;
  failedDocuments: number;
  totalChunks: number;
  embeddedChunks: number;
  embeddingProvider: string;
  chatProvider: string;
}

export interface DocumentChunkPreview {
  id: string;
  chunkIndex: number;
  content: string;
  tokenEstimate: number;
}

export interface DocumentPreviewResponse {
  documentId: string;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  status: DocumentStatus;
  errorMessage: string | null;
  chunks: DocumentChunkPreview[];
}

export type WorkflowStepType = 'KNOWLEDGE_SEARCH' | 'APPROVAL' | 'ACTION_LOG';

export type WorkflowRunStatus =
  | 'PENDING'
  | 'RUNNING'
  | 'WAITING_APPROVAL'
  | 'COMPLETED'
  | 'REJECTED'
  | 'FAILED'
  | 'CANCELLED';

export type WorkflowStepStatus =
  | 'PENDING'
  | 'RUNNING'
  | 'WAITING_APPROVAL'
  | 'COMPLETED'
  | 'REJECTED'
  | 'FAILED'
  | 'SKIPPED';

export type ApprovalDecision = 'APPROVE' | 'REJECT';

export interface WorkflowDefinitionStep {
  id: string;
  stepOrder: number;
  name: string;
  stepType: WorkflowStepType;
  requiredRole: WorkspaceRole;
  configPrompt: string | null;
}

export interface WorkflowDefinition {
  id: string;
  workspaceId: string;
  name: string;
  description: string | null;
  createdBy: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  steps: WorkflowDefinitionStep[];
}

export interface CreateWorkflowPayload {
  name: string;
  description?: string;
  steps: {
    name: string;
    stepType: WorkflowStepType;
    requiredRole?: WorkspaceRole;
    configPrompt?: string;
  }[];
}

export interface StartWorkflowRunPayload {
  documentId?: string;
  inputText?: string;
}

export interface StepDecisionPayload {
  decision: ApprovalDecision;
  comment?: string;
}

export interface WorkflowRunStep {
  id: string;
  stepOrder: number;
  name: string;
  stepType: WorkflowStepType;
  requiredRole: WorkspaceRole;
  configPrompt: string | null;
  status: WorkflowStepStatus;
  outputSummary: string | null;
  actedBy: string | null;
  actedByName: string | null;
  actionComment: string | null;
  startedAt: string | null;
  completedAt: string | null;
}

export interface WorkflowAuditLog {
  id: string;
  stepOrder: number | null;
  actorId: string;
  actorName: string | null;
  action: string;
  details: string | null;
  createdAt: string;
}

export interface WorkflowRun {
  id: string;
  workspaceId: string;
  workflowId: string;
  workflowName: string;
  triggeredBy: string;
  triggeredByName: string | null;
  documentId: string | null;
  inputText: string | null;
  status: WorkflowRunStatus;
  currentStepOrder: number;
  startedAt: string | null;
  completedAt: string | null;
  createdAt: string;
  steps: WorkflowRunStep[];
  auditLogs: WorkflowAuditLog[];
}
