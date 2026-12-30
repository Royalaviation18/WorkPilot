import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { useNavigate } from 'react-router-dom';
import { LogOut, UserCog } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';

function getInitials(fullName: string | undefined): string {
  if (!fullName) return 'U';
  const parts = fullName.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return 'U';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

interface MenuPosition {
  top: number;
  right: number;
}

/**
 * Header settings dropdown offering quick navigation to Manage Profile and Log Out.
 */
export function AccountMenu() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const [open, setOpen] = useState(false);
  const [coords, setCoords] = useState<MenuPosition | null>(null);
  const triggerRef = useRef<HTMLButtonElement | null>(null);
  const menuRef = useRef<HTMLDivElement | null>(null);

  const updatePosition = useCallback(() => {
    const trigger = triggerRef.current;
    if (!trigger) return;
    const rect = trigger.getBoundingClientRect();
    setCoords({
      top: rect.bottom + 6,
      right: Math.max(12, window.innerWidth - rect.right),
    });
  }, []);

  useLayoutEffect(() => {
    if (!open) return;
    updatePosition();
  }, [open, updatePosition]);

  useEffect(() => {
    if (!open) return;

    const handleOutside = (event: MouseEvent) => {
      const target = event.target as Node;
      if (triggerRef.current?.contains(target) || menuRef.current?.contains(target)) {
        return;
      }
      setOpen(false);
    };
    const handleKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpen(false);
        triggerRef.current?.focus();
      }
    };

    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('keydown', handleKey);
    window.addEventListener('resize', updatePosition);
    window.addEventListener('scroll', updatePosition, true);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('keydown', handleKey);
      window.removeEventListener('resize', updatePosition);
      window.removeEventListener('scroll', updatePosition, true);
    };
  }, [open, updatePosition]);

  const handleManageProfile = () => {
    setOpen(false);
    navigate('/profile');
  };

  const handleLogout = async () => {
    setOpen(false);
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <>
      <button
        ref={triggerRef}
        type="button"
        className={`account-avatar-btn ${open ? 'account-menu-open' : ''}`}
        aria-expanded={open}
        aria-haspopup="menu"
        aria-label="Account menu"
        title={user?.fullName ?? 'Account menu'}
        onClick={() => setOpen((prev) => !prev)}
      >
        {getInitials(user?.fullName)}
      </button>

      {open &&
        coords &&
        createPortal(
          <div
            ref={menuRef}
            role="menu"
            className="custom-select-menu account-menu-popover"
            style={{ top: `${coords.top}px`, right: `${coords.right}px` }}
          >
            {user && (
              <div className="account-menu-header">
                <div className="account-menu-name">{user.fullName}</div>
                <div className="account-menu-email">{user.email}</div>
              </div>
            )}
            <button
              type="button"
              role="menuitem"
              className="custom-select-option"
              onClick={handleManageProfile}
            >
              <div className="account-menu-item-row">
                <UserCog size={15} />
                <span>Manage profile</span>
              </div>
            </button>
            <div className="account-menu-divider" role="separator" />
            <button
              type="button"
              role="menuitem"
              className="custom-select-option account-menu-danger"
              onClick={handleLogout}
            >
              <div className="account-menu-item-row">
                <LogOut size={15} />
                <span>Log out</span>
              </div>
            </button>
          </div>,
          document.body
        )}
    </>
  );
}
