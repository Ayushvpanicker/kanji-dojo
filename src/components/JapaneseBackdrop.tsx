import type { CSSProperties } from 'react';
import { useReducedMotion } from 'framer-motion';
import type { ThemeMode } from '../types/kanji';

export interface JapaneseBackdropProps {
  theme: ThemeMode;
}

interface FloatingParticle {
  id: string;
  left: string;
  top: string;
  size: number;
  duration: string;
  delay: string;
  opacity: number;
}

const SAKURA_PETALS: FloatingParticle[] = [
  { id: 'petal-1', left: '7%', top: '-4%', size: 15, duration: '19s', delay: '0s', opacity: 0.6 },
  { id: 'petal-2', left: '21%', top: '-6%', size: 12, duration: '23s', delay: '-6s', opacity: 0.5 },
  { id: 'petal-3', left: '38%', top: '-5%', size: 14, duration: '17s', delay: '-11s', opacity: 0.55 },
  { id: 'petal-4', left: '57%', top: '-4%', size: 11, duration: '22s', delay: '-4s', opacity: 0.45 },
  { id: 'petal-5', left: '74%', top: '-7%', size: 16, duration: '20s', delay: '-13s', opacity: 0.58 },
  { id: 'petal-6', left: '89%', top: '-5%', size: 13, duration: '24s', delay: '-8s', opacity: 0.48 },
];

const LANTERN_EMBERS: FloatingParticle[] = [
  { id: 'ember-1', left: '10%', top: '86%', size: 10, duration: '15s', delay: '0s', opacity: 0.65 },
  { id: 'ember-2', left: '26%', top: '92%', size: 7, duration: '19s', delay: '-5s', opacity: 0.5 },
  { id: 'ember-3', left: '44%', top: '88%', size: 9, duration: '16s', delay: '-10s', opacity: 0.6 },
  { id: 'ember-4', left: '63%', top: '94%', size: 8, duration: '21s', delay: '-3s', opacity: 0.52 },
  { id: 'ember-5', left: '79%', top: '89%', size: 11, duration: '17s', delay: '-8s', opacity: 0.62 },
  { id: 'ember-6', left: '92%', top: '91%', size: 7, duration: '20s', delay: '-12s', opacity: 0.48 },
];

/**
 * Non-interactive Japanese SVG backdrop with Seigaiha waves, Enso brush watermark,
 * and drifting sakura petals (light) or warm lantern embers (dark).
 */
export function JapaneseBackdrop({ theme }: JapaneseBackdropProps) {
  const prefersReducedMotion = useReducedMotion();
  const isDark = theme === 'dark';

  return (
    <div
      aria-hidden="true"
      data-testid="japanese-backdrop"
      data-theme-mode={theme}
      className="pointer-events-none fixed inset-0 z-0 overflow-hidden select-none"
    >
      {/* Subtle Seigaiha (traditional wave) repeating SVG pattern */}
      <svg
        className="h-full w-full"
        style={{ opacity: isDark ? 0.045 : 0.04 }}
        xmlns="http://www.w3.org/2000/svg"
      >
        <defs>
          <pattern
            id="kanji-dojo-seigaiha"
            width="80"
            height="40"
            patternUnits="userSpaceOnUse"
          >
            <g
              fill="none"
              stroke="currentColor"
              strokeWidth="1.15"
              className="text-fg"
            >
              {/* Row 1 waves */}
              <circle cx="0" cy="40" r="36" />
              <circle cx="0" cy="40" r="27" />
              <circle cx="0" cy="40" r="18" />
              <circle cx="0" cy="40" r="9" />
              <circle cx="80" cy="40" r="36" />
              <circle cx="80" cy="40" r="27" />
              <circle cx="80" cy="40" r="18" />
              <circle cx="80" cy="40" r="9" />
              {/* Offset Row 2 wave */}
              <circle cx="40" cy="20" r="36" />
              <circle cx="40" cy="20" r="27" />
              <circle cx="40" cy="20" r="18" />
              <circle cx="40" cy="20" r="9" />
            </g>
          </pattern>
        </defs>
        <rect width="100%" height="100%" fill="url(#kanji-dojo-seigaiha)" />
      </svg>

      {/* Subtle Enso brush-stroke circle watermark */}
      <svg
        viewBox="0 0 240 240"
        className="absolute -top-16 -right-16 h-80 w-80 sm:h-[26rem] sm:w-[26rem]"
        style={{ opacity: isDark ? 0.055 : 0.045 }}
      >
        <path
          d="M 182 54 C 146 24, 86 24, 52 60 C 18 96, 18 154, 56 188 C 94 222, 154 218, 188 182 C 216 152, 220 106, 198 76"
          fill="none"
          stroke="currentColor"
          strokeWidth="16"
          strokeLinecap="round"
          className="text-accent"
        />
        <path
          d="M 178 58 C 145 32, 92 31, 58 64 C 28 94, 28 148, 62 180"
          fill="none"
          stroke="currentColor"
          strokeWidth="5"
          strokeLinecap="round"
          className="text-fg"
          opacity="0.45"
        />
      </svg>

      {/* Light mode: drifting Sakura petals */}
      {!isDark &&
        SAKURA_PETALS.map((petal) => {
          const style: CSSProperties = {
            left: petal.left,
            top: prefersReducedMotion ? '14%' : petal.top,
            opacity: prefersReducedMotion ? petal.opacity * 0.45 : undefined,
            '--fall-duration': petal.duration,
            '--fall-delay': petal.delay,
          } as CSSProperties;

          return (
            <svg
              key={petal.id}
              width={petal.size}
              height={petal.size}
              viewBox="0 0 24 24"
              style={style}
              className={`absolute ${prefersReducedMotion ? '' : 'animate-sakura-fall'}`}
            >
              <path
                d="M12 2 C15 6, 20 9, 19 15 C18 19, 14.5 21.5, 12 22 C9.5 21.5, 6 19, 5 15 C4 9, 9 6, 12 2 Z M12 2 L10.6 5.5 L12 4.6 L13.4 5.5 Z"
                fill="#e28c96"
                fillOpacity="0.62"
              />
            </svg>
          );
        })}

      {/* Dark mode: floating warm lantern embers */}
      {isDark &&
        LANTERN_EMBERS.map((ember) => {
          const style: CSSProperties = {
            left: ember.left,
            top: prefersReducedMotion ? '78%' : ember.top,
            opacity: prefersReducedMotion ? ember.opacity * 0.4 : undefined,
            '--float-duration': ember.duration,
            '--float-delay': ember.delay,
          } as CSSProperties;

          return (
            <svg
              key={ember.id}
              width={ember.size * 2}
              height={ember.size * 2}
              viewBox="0 0 24 24"
              style={style}
              className={`absolute ${prefersReducedMotion ? '' : 'animate-ember-float'}`}
            >
              <defs>
                <radialGradient id={`glow-${ember.id}`} cx="50%" cy="50%" r="50%">
                  <stop offset="0%" stopColor="#ffcf8b" stopOpacity="0.95" />
                  <stop offset="45%" stopColor="#e8735f" stopOpacity="0.45" />
                  <stop offset="100%" stopColor="#e8735f" stopOpacity="0" />
                </radialGradient>
              </defs>
              <circle cx="12" cy="12" r="10" fill={`url(#glow-${ember.id})`} />
            </svg>
          );
        })}
    </div>
  );
}
