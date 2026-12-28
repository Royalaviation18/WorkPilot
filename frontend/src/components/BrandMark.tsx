interface BrandMarkProps {
  size?: 'sm' | 'md' | 'lg';
}

/**
 * Shared WorkPilot geometric brand mark (rotated forest-olive square with off-center dot).
 */
export function BrandMark({ size = 'sm' }: BrandMarkProps) {
  const sizeClass = size === 'sm' ? '' : ` gather-mark-${size}`;
  return (
    <span className={`gather-mark${sizeClass}`} aria-hidden="true">
      <span className="gather-mark-dot" />
    </span>
  );
}
