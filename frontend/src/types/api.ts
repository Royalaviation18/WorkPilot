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
