import { useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ArrowUpRight, Folder, LayoutGrid, Users } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import {
  HeroTeamIllustration,
  IdeaCycleIllustration,
  MomentumIllustration,
} from '../components/EditorialIllustrations';
import { PublicLayout } from '../components/PublicLayout';

export function LandingPage() {
  const { user } = useAuth();
  const { hash } = useLocation();

  useEffect(() => {
    if (!hash) return;
    const target = document.getElementById(hash.slice(1));
    if (target) {
      target.scrollIntoView({ behavior: 'smooth' });
    }
  }, [hash]);

  return (
    <PublicLayout>
      <section className="hero-section">
        <div className="hero-copy">
          <h1 className="hero-title animate-in delay-1">
            The whole workspace,
            <br />
            at a glance.
          </h1>

          <p className="hero-subtitle animate-in delay-2">
            Plans, docs, and workflows in one calm place,
            <br />
            so your team always knows what’s next.
          </p>

          <div className="hero-ctas animate-in delay-3">
            <Link
              to={user ? '/workspaces' : '/register'}
              className="btn btn-primary btn-hero"
            >
              {user ? 'Open your workspace' : 'Find your flow'}
              <ArrowUpRight size={16} strokeWidth={1.75} />
            </Link>
            <Link to="/features" className="see-how-link">
              See how it works
            </Link>
          </div>
        </div>

        <div className="hero-art animate-in delay-2">
          <HeroTeamIllustration />
        </div>
      </section>

      <section id="features" className="bento-three animate-in delay-3">
        <Link to="/features" className="editorial-card editorial-card-link">
          <div className="editorial-card-icon">
            <LayoutGrid size={26} strokeWidth={1.35} />
          </div>
          <h2>Plan with clarity</h2>
          <p className="text-muted">Set workspaces and roles in one click.</p>
        </Link>

        <Link to="/features" className="editorial-card editorial-card-link">
          <div className="editorial-card-icon">
            <Folder size={26} strokeWidth={1.35} />
          </div>
          <h2>Keep it all together</h2>
          <p className="text-muted">Docs and files live securely next to the work.</p>
        </Link>

        <Link to="/features" className="editorial-card editorial-card-link">
          <div className="editorial-card-icon">
            <Users size={26} strokeWidth={1.35} />
          </div>
          <h2>Make room for everyone</h2>
          <p className="text-muted">Owner, Admin, Member, and Viewer access.</p>
        </Link>
      </section>

      <section id="workflows" className="bento-two animate-in delay-4">
        <article className="editorial-story-card">
          <div className="story-copy">
            <h2>
              Room for your
              <br />
              next big idea.
            </h2>
            <p className="text-muted">
              Upload specs, draft together, and organize knowledge across isolated workspaces.
            </p>
          </div>
          <div className="story-art">
            <IdeaCycleIllustration />
          </div>
        </article>

        <article className="editorial-story-card">
          <div className="story-copy">
            <h2>
              Momentum
              <br />
              you can feel.
            </h2>
            <p className="text-muted">
              Same rhythm, fewer handoffs. Reliable processing and clear status at every step.
            </p>
          </div>
          <div className="story-art">
            <MomentumIllustration />
          </div>
        </article>
      </section>
    </PublicLayout>
  );
}
