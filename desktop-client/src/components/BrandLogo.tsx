import React from 'react';

interface BrandLogoProps {
  size?: number;
  variant?: 'default' | 'brutalist';
  showWordmark?: boolean;
}

/**
 * Official VulnFollowUp Figma brand mark: white circle with dark V-check
 * paired optionally with the "ulnFollowUp" wordmark.
 */
export const BrandLogo: React.FC<BrandLogoProps> = ({
  size = 24,
  showWordmark = false,
}) => {
  return (
    <span
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: showWordmark ? '7px' : 0,
        lineHeight: 1,
        flexShrink: 0,
      }}
      aria-label="VulnFollowUp"
    >
      <svg
        width={size}
        height={size}
        viewBox="0 0 36 36"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-hidden="true"
        style={{ flexShrink: 0, display: 'block' }}
      >
        <circle
          cx="18"
          cy="18"
          r="17"
          fill="var(--accent-primary)"
        />
        <path
          d="M9.6 16.4L15.8 25.0L26.2 10.6"
          stroke="var(--accent-primary-ink)"
          strokeWidth="3.8"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
      {showWordmark && (
        <span
          style={{
            fontFamily: 'var(--font-sans)',
            fontSize: `${Math.max(14, Math.round(size * 0.68))}px`,
            letterSpacing: '-0.03em',
            color: 'var(--ink-primary)',
          }}
        >
          <strong style={{ fontWeight: 700 }}>uln</strong>
          <span style={{ fontWeight: 400 }}>Follow</span>
          <strong style={{ fontWeight: 700 }}>Up</strong>
        </span>
      )}
    </span>
  );
};
