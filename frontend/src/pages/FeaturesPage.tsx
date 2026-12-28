import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowUpRight,
  CheckCircle2,
  FileCheck2,
  KeyRound,
  Layers,
  Shield,
  Sparkles,
  UploadCloud,
  Workflow,
} from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { PublicLayout } from '../components/PublicLayout';

type PillarId = 'workspaces' | 'documents' | 'workflows';

interface PillarDetail {
  id: PillarId;
  tabLabel: string;
  badge: string;
  title: string;
  summary: string;
  bullets: string[];
  previewTitle: string;
  previewRows: { left: string; right: string; tone?: 'accent' | 'success' | 'muted' }[];
}

const PILLARS: PillarDetail[] = [
  {
    id: 'workspaces',
    tabLabel: 'Workspaces & RBAC',
    badge: 'Live now',
    title: 'Multi-tenant workspaces with clear role boundaries.',
    summary:
      'Every team, project, or client gets an isolated workspace container. Permissions are enforced server-side before touching any document or member record.',
    bullets: [
      'Hierarchical roles: OWNER > ADMIN > MEMBER > VIEWER',
      'Last-owner protection prevents accidental lockouts',
      'Automatic URL-safe slugs and instant workspace switching',
    ],
    previewTitle: 'Role Matrix · backend-team',
    previewRows: [
      { left: 'OWNER', right: 'Full control, assign owners, manage all docs', tone: 'accent' },
      { left: 'ADMIN', right: 'Invite members, update roles, manage docs', tone: 'accent' },
      { left: 'MEMBER', right: 'Upload docs, delete own uploads, view team', tone: 'success' },
      { left: 'VIEWER', right: 'Read-only access to workspace documents', tone: 'muted' },
    ],
  },
  {
    id: 'documents',
    tabLabel: 'Document Vault',
    badge: 'Live now',
    title: 'Reliable object storage paired with verified metadata.',
    summary:
      'Files stream into S3-compatible MinIO storage under workspace-scoped keys, while PostgreSQL tracks integrity checksums and ingestion states.',
    bullets: [
      'Drag-and-drop uploads up to 25 MB (PDF, Markdown, TXT, CSV, JSON, DOCX)',
      'SHA-256 checksums and filename sanitization on every upload',
      'Authenticated binary downloads and automatic orphan cleanup',
    ],
    previewTitle: 'Storage Pipeline · MinIO + Postgres',
    previewRows: [
      { left: '1. Validate', right: 'Size ≤ 25 MB & allowed MIME/extension', tone: 'success' },
      { left: '2. Object Store', right: 'workspaces/{id}/documents/{docId}/file', tone: 'accent' },
      { left: '3. Checksum', right: 'SHA-256 persisted in document.documents', tone: 'success' },
      { left: '4. Status', right: 'UPLOADED → ready for async indexing', tone: 'muted' },
    ],
  },
  {
    id: 'workflows',
    tabLabel: 'Workflows & AI',
    badge: 'Up next',
    title: 'Asynchronous workflows grounded in your team knowledge.',
    summary:
      'WorkPilot’s modular monolith is designed so document uploads emit domain events that feed Kafka workers, pgvector RAG, and human-approved MCP tools.',
    bullets: [
      'Kafka event backbone with idempotent consumers & dead-letter queues',
      'pgvector chunking & semantic retrieval with source citations',
      'MCP tool connectors with explicit human-in-the-loop approval',
    ],
    previewTitle: 'Execution Flow · Event-Driven',
    previewRows: [
      { left: 'DocumentUploaded', right: 'Emitted atomically after upload', tone: 'accent' },
      { left: 'Chunk & Embed', right: 'Indexed into workspace pgvector store', tone: 'muted' },
      { left: 'Agent Run', right: 'Grounded answer with file citations', tone: 'muted' },
      { left: 'MCP Action', right: 'Requires approval before external writes', tone: 'muted' },
    ],
  },
];

const CAPABILITIES = [
  {
    icon: Shield,
    title: 'Strict Tenant Isolation',
    description: 'Every query scopes by workspaceId and verifies membership through WorkspaceAccessService.',
  },
  {
    icon: UploadCloud,
    title: 'S3-Compatible Storage',
    description: 'Built on AWS SDK v2 against MinIO locally, ready for cloud S3 without code changes.',
  },
  {
    icon: FileCheck2,
    title: 'Integrity & Lifecycle',
    description: 'SHA-256 file hashes, filename sanitization, and clean state transitions per document.',
  },
  {
    icon: KeyRound,
    title: 'Stateless JWT Auth',
    description: 'Short-lived HS256 access tokens with single-use refresh token rotation and revocation.',
  },
  {
    icon: Workflow,
    title: 'Async Workflows',
    description: 'Clean domain events ready to power multi-step background processing and retries.',
  },
  {
    icon: Sparkles,
    title: 'RAG & MCP Ready',
    description: 'Isolated knowledge schema with pgvector prepared for workspace-scoped AI retrieval.',
  },
] as const;

export function FeaturesPage() {
  const { user } = useAuth();
  const [selectedPillar, setSelectedPillar] = useState<PillarId>('workspaces');

  const activePillar = PILLARS.find((pillar) => pillar.id === selectedPillar) ?? PILLARS[0];

  return (
    <PublicLayout>
      <section className="features-hero animate-in delay-1">
        <div className="features-hero-copy">
          <span className="features-eyebrow">
            <Layers size={14} strokeWidth={1.6} />
            WorkPilot Platform
          </span>
          <h1 className="hero-title">
            Everything your team needs,
            <br />
            structured by design.
          </h1>
          <p className="hero-subtitle">
            Explore how WorkPilot combines calm team workspaces, reliable document storage, and
            workflow foundations under one roof.
          </p>
        </div>

        <div className="features-hero-actions">
          <Link to={user ? '/workspaces' : '/register'} className="btn btn-primary btn-hero">
            {user ? 'Open workspaces' : 'Start a workspace'}
            <ArrowUpRight size={16} strokeWidth={1.75} />
          </Link>
          {!user && (
            <Link to="/login" className="see-how-link">
              Sign in to existing account
            </Link>
          )}
        </div>
      </section>

      <section className="pillar-section animate-in delay-2" aria-label="Core pillars">
        <div className="pillar-tabs" role="tablist">
          {PILLARS.map((pillar) => (
            <button
              key={pillar.id}
              type="button"
              role="tab"
              aria-selected={pillar.id === activePillar.id}
              className={`pillar-tab ${pillar.id === activePillar.id ? 'pillar-tab-active' : ''}`}
              onClick={() => setSelectedPillar(pillar.id)}
            >
              <span>{pillar.tabLabel}</span>
              <span className="pillar-tab-badge">{pillar.badge}</span>
            </button>
          ))}
        </div>

        <div className="pillar-panel" role="tabpanel">
          <div className="pillar-copy">
            <span className="badge badge-role-owner">{activePillar.badge}</span>
            <h2>{activePillar.title}</h2>
            <p className="text-muted">{activePillar.summary}</p>
            <ul className="pillar-bullets">
              {activePillar.bullets.map((bullet) => (
                <li key={bullet}>
                  <CheckCircle2 size={16} strokeWidth={1.6} />
                  <span>{bullet}</span>
                </li>
              ))}
            </ul>
          </div>

          <div className="pillar-preview">
            <div className="pillar-preview-header">{activePillar.previewTitle}</div>
            <div className="pillar-preview-rows">
              {activePillar.previewRows.map((row) => (
                <div key={row.left} className="pillar-preview-row">
                  <span className={`pillar-row-key tone-${row.tone ?? 'muted'}`}>{row.left}</span>
                  <span className="text-muted">{row.right}</span>
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      <section className="capabilities-section animate-in delay-3">
        <div className="capabilities-header">
          <h2>Built-in platform capabilities</h2>
          <p className="text-muted">Clean boundaries, defensive error handling, and production defaults.</p>
        </div>

        <div className="capabilities-grid">
          {CAPABILITIES.map((item) => {
            const Icon = item.icon;
            return (
              <article key={item.title} className="editorial-card">
                <div className="editorial-card-icon">
                  <Icon size={24} strokeWidth={1.35} />
                </div>
                <h3>{item.title}</h3>
                <p className="text-muted">{item.description}</p>
              </article>
            );
          })}
        </div>
      </section>

      <section className="features-cta-banner animate-in delay-4">
        <div>
          <h2>Ready to organize your workspace?</h2>
          <p className="text-muted">Create an account in seconds and upload your first document.</p>
        </div>
        <div className="features-cta-buttons">
          <Link to={user ? '/workspaces' : '/register'} className="btn btn-primary btn-hero">
            {user ? 'Go to workspaces' : 'Get started'}
            <ArrowUpRight size={16} strokeWidth={1.75} />
          </Link>
        </div>
      </section>
    </PublicLayout>
  );
}
