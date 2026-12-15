import { useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import { ChevronDown, ChevronUp, Sparkles } from 'lucide-react';
import type { MascotMessage, MascotMood, ThemeMode } from '../types/kanji';

export interface ChibiSenseiProps {
  mood: MascotMood;
  message?: MascotMessage | null;
  theme: ThemeMode;
  onPat?: () => void;
}

const DEFAULT_MESSAGES: Record<MascotMood, MascotMessage> = {
  idle: { jp: '今日も一歩ずつ！', en: 'One kanji at a time!' },
  thinking: { jp: 'うーん、何かな？', en: 'Hmm, can you recall it?' },
  happy: { jp: 'すごい！いい調子！', en: 'Great job, keep going!' },
  encourage: { jp: '大丈夫、ファイト！', en: 'You got this, keep trying!' },
  celebrate: { jp: 'やったー！完璧！', en: 'Amazing mastery!' },
};

const M3_EASE = [0.05, 0.7, 0.1, 1.0] as const;

export function ChibiSensei({ mood, message, theme, onPat }: ChibiSenseiProps) {
  const [minimized, setMinimized] = useState(false);
  const [patPulse, setPatPulse] = useState(0);
  const reduceMotion = useReducedMotion();

  const activeMessage = message ?? DEFAULT_MESSAGES[mood];
  const isDark = theme === 'dark';

  // Palette adapted cleanly to Paper & Ink / Sumi Dark
  const furMain = isDark ? '#e69b56' : '#e88b3d';
  const furShadow = isDark ? '#c67835' : '#cf7024';
  const furCream = isDark ? '#f6ebd8' : '#fff9ef';
  const earInner = isDark ? '#e8735f' : '#f29e95';
  const ribbonColor = isDark ? '#e8735f' : '#b8402f';
  const haoriColor = isDark ? '#2d5364' : '#1f6f86';
  const inkColor = isDark ? '#241b15' : '#2b211a';

  function handlePatClick() {
    setPatPulse((n) => n + 1);
    onPat?.();
  }

  // Head motion per mood (compositor-only transform)
  const headAnimate = reduceMotion
    ? {}
    : mood === 'happy'
      ? { y: [0, -5, 0], rotate: [0, -2, 2, 0] }
      : mood === 'celebrate'
        ? { y: [0, -8, 0, -5, 0], rotate: [0, -4, 4, 0] }
        : mood === 'thinking'
          ? { y: [0, -1.5, 0], rotate: -6 }
          : mood === 'encourage'
            ? { y: [0, 2, 0], rotate: [0, 3, 0] }
            : { y: [0, -2, 0], rotate: 0 };

  const headTransition = reduceMotion
    ? { duration: 0 }
    : mood === 'idle'
      ? { duration: 3.2, repeat: Infinity, ease: 'easeInOut' as const }
      : mood === 'thinking'
        ? { duration: 0.45, ease: M3_EASE }
        : { duration: 0.8, repeat: mood === 'celebrate' ? 2 : 1, ease: M3_EASE };

  const tailAnimate = reduceMotion
    ? {}
    : mood === 'happy' || mood === 'celebrate'
      ? { rotate: [-12, 16, -12] }
      : mood === 'encourage'
        ? { rotate: [-3, 3, -3] }
        : { rotate: [-6, 8, -6] };

  const tailTransition = reduceMotion
    ? { duration: 0 }
    : {
        duration: mood === 'happy' || mood === 'celebrate' ? 0.55 : 2.2,
        repeat: Infinity,
        ease: 'easeInOut' as const,
      };

  if (minimized) {
    return (
      <div className="fixed right-4 bottom-4 z-30 flex items-center gap-1.5">
        <button
          type="button"
          onClick={() => setMinimized(false)}
          aria-label="Expand Kon-sensei mascot"
          className="inline-flex items-center gap-2 rounded-full border border-line bg-surface px-3.5 py-2 text-xs font-semibold text-fg shadow-lg transition-colors hover:border-accent hover:text-accent"
        >
          <span className="inline-flex h-5 w-5 items-center justify-center rounded-full bg-accent-soft font-serif text-[11px] font-bold text-accent">
            狐
          </span>
          <span className="font-maru">コン先生</span>
          <ChevronUp className="h-3.5 w-3.5 text-muted" />
        </button>
      </div>
    );
  }

  return (
    <aside
      aria-label="Kon-sensei study mascot"
      data-mood={mood}
      className="fixed right-4 bottom-4 z-30 flex max-w-[300px] items-end gap-2 sm:right-6 sm:bottom-6"
    >
      {/* Speech Bubble */}
      <div className="relative mb-3 flex flex-col items-end">
        <AnimatePresence mode="wait">
          <motion.div
            key={`${mood}-${activeMessage.jp}-${patPulse}`}
            initial={reduceMotion ? false : { opacity: 0, y: 6, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            transition={{ duration: 0.22, ease: M3_EASE }}
            className="washi-surface relative rounded-2xl rounded-br-sm border border-line px-3.5 py-2.5 shadow-md"
          >
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                <p className="font-maru text-xs font-bold text-fg leading-snug">
                  {activeMessage.jp}
                </p>
                <p className="mt-0.5 text-[11px] text-muted leading-tight">
                  {activeMessage.en}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setMinimized(true)}
                aria-label="Minimize Kon-sensei mascot"
                className="inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-md text-muted transition-colors hover:bg-surface-2 hover:text-fg"
              >
                <ChevronDown className="h-3.5 w-3.5" />
              </button>
            </div>
          </motion.div>
        </AnimatePresence>
      </div>

      {/* Interactive Chibi Kitsune Sensei SVG */}
      <motion.button
        type="button"
        onClick={handlePatClick}
        aria-label="Pat Kon-sensei for a study tip"
        data-testid="chibi-sensei-button"
        whileHover={reduceMotion ? undefined : { scale: 1.05 }}
        whileTap={reduceMotion ? undefined : { scale: 0.94 }}
        transition={{ duration: 0.16, ease: M3_EASE }}
        className="group relative flex h-24 w-24 shrink-0 items-center justify-center rounded-2xl focus:outline-none focus-visible:ring-2 focus-visible:ring-accent"
      >
        <svg
          viewBox="0 0 120 120"
          className="h-24 w-24 overflow-visible drop-shadow-sm"
          role="img"
          aria-label={`Kon-sensei looking ${mood}`}
        >
          {/* Ground shadow */}
          <ellipse cx="60" cy="111" rx="28" ry="5" fill={inkColor} opacity="0.14" />

          {/* Fluffy Wagging Tail */}
          <motion.g
            animate={tailAnimate}
            transition={tailTransition}
            style={{ originX: '76px', originY: '92px' }}
          >
            <path
              d="M74,93 C95,90 109,75 103,60 C99,50 86,54 84,66 C82,76 74,84 70,89 Z"
              fill={furMain}
              stroke={inkColor}
              strokeWidth="2.2"
              strokeLinejoin="round"
            />
            {/* Cream tail tip */}
            <path
              d="M96,57 C101,56 105,61 102,68 C98,70 93,67 91,63 C92,59 94,57 96,57 Z"
              fill={furCream}
            />
          </motion.g>

          {/* Body / Cozy Haori Robe */}
          <g>
            {/* Torso */}
            <path
              d="M39,77 C37,93 38,106 44,108 L76,108 C82,106 83,93 81,77 Z"
              fill={haoriColor}
              stroke={inkColor}
              strokeWidth="2.2"
              strokeLinejoin="round"
            />
            {/* Inner Kimono V-Collar */}
            <path
              d="M49,77 L60,92 L71,77 Z"
              fill={furCream}
              stroke={inkColor}
              strokeWidth="1.8"
              strokeLinejoin="round"
            />
            {/* Tiny Hanko Kanji Badge */}
            <rect
              x="64"
              y="88"
              width="12"
              height="12"
              rx="2.5"
              fill={ribbonColor}
              stroke={furCream}
              strokeWidth="1"
            />
            <text
              x="70"
              y="97"
              textAnchor="middle"
              fontSize="8"
              fontWeight="700"
              fill="#fffdf8"
              style={{ fontFamily: 'var(--font-serif)' }}
            >
              漢
            </text>
            {/* Cute Paws */}
            <ellipse
              cx="41"
              cy="91"
              rx="5.5"
              ry="4.5"
              fill={furCream}
              stroke={inkColor}
              strokeWidth="2"
            />
            <ellipse
              cx="79"
              cy="91"
              rx="5.5"
              ry="4.5"
              fill={furCream}
              stroke={inkColor}
              strokeWidth="2"
            />
          </g>

          {/* Animated Head + Ears + Hachimaki + Expression */}
          <motion.g
            animate={headAnimate}
            transition={headTransition}
            style={{ originX: '60px', originY: '62px' }}
          >
            {/* Left Fox Ear */}
            <motion.g
              animate={
                reduceMotion
                  ? {}
                  : mood === 'thinking' || mood === 'happy'
                    ? { rotate: [-4, 4, -4] }
                    : { rotate: 0 }
              }
              transition={{ duration: 1.6, repeat: Infinity, ease: 'easeInOut' }}
              style={{ originX: '40px', originY: '36px' }}
            >
              <path
                d="M27,44 L24,14 L49,29 Z"
                fill={furMain}
                stroke={inkColor}
                strokeWidth="2.2"
                strokeLinejoin="round"
              />
              <path d="M30,39 L28,20 L44,30 Z" fill={earInner} />
            </motion.g>

            {/* Right Fox Ear */}
            <motion.g
              animate={
                reduceMotion
                  ? {}
                  : mood === 'thinking' || mood === 'happy'
                    ? { rotate: [4, -4, 4] }
                    : { rotate: 0 }
              }
              transition={{ duration: 1.6, repeat: Infinity, ease: 'easeInOut' }}
              style={{ originX: '80px', originY: '36px' }}
            >
              <path
                d="M93,44 L96,14 L71,29 Z"
                fill={furMain}
                stroke={inkColor}
                strokeWidth="2.2"
                strokeLinejoin="round"
              />
              <path d="M90,39 L92,20 L76,30 Z" fill={earInner} />
            </motion.g>

            {/* Chibi Fox Head */}
            <path
              d="M26,56 C26,35 42,27 60,27 C78,27 94,35 94,56 C94,72 80,82 60,82 C40,82 26,72 26,56 Z"
              fill={furMain}
              stroke={inkColor}
              strokeWidth="2.2"
            />

            {/* Cream Fox Cheeks / Muzzle Fur */}
            <path
              d="M28,59 C33,55 43,58 51,63 C55,66 65,66 69,63 C77,58 87,55 92,59 C91,73 78,81 60,81 C42,81 29,73 28,59 Z"
              fill={furCream}
            />

            {/* Scholar Hachimaki Headband */}
            <path
              d="M32,42 C44,37 76,37 88,42 L89,48 C76,43 44,43 31,48 Z"
              fill={ribbonColor}
              stroke={inkColor}
              strokeWidth="1.6"
              strokeLinejoin="round"
            />
            {/* Hachimaki trailing knot on right */}
            <path
              d="M88,44 L99,40 L96,47 Z"
              fill={ribbonColor}
              stroke={inkColor}
              strokeWidth="1.5"
              strokeLinejoin="round"
            />
            <path
              d="M88,46 L98,52 L93,54 Z"
              fill={ribbonColor}
              stroke={inkColor}
              strokeWidth="1.5"
              strokeLinejoin="round"
            />

            {/* Warm Cheek Blush */}
            <ellipse
              cx="39"
              cy="64"
              rx="5.5"
              ry="3"
              fill={earInner}
              opacity={mood === 'happy' || mood === 'celebrate' ? 0.85 : 0.45}
            />
            <ellipse
              cx="81"
              cy="64"
              rx="5.5"
              ry="3"
              fill={earInner}
              opacity={mood === 'happy' || mood === 'celebrate' ? 0.85 : 0.45}
            />

            {/* Mood-based Eyes */}
            {mood === 'happy' || mood === 'celebrate' ? (
              <g fill="none" stroke={inkColor} strokeWidth="2.5" strokeLinecap="round">
                <path d="M40,57 Q45,51 50,57" />
                <path d="M70,57 Q75,51 80,57" />
              </g>
            ) : mood === 'encourage' ? (
              <g fill="none" stroke={inkColor} strokeWidth="2.3" strokeLinecap="round">
                <path d="M40,56 Q45,53 50,56" />
                <path d="M70,56 Q75,53 80,56" />
              </g>
            ) : (
              <motion.g
                animate={reduceMotion ? {} : { scaleY: [1, 1, 0.1, 1] }}
                transition={{
                  duration: 4.2,
                  times: [0, 0.92, 0.96, 1],
                  repeat: Infinity,
                }}
                style={{ originX: '60px', originY: '56px' }}
              >
                <circle cx={mood === 'thinking' ? 46 : 45} cy="56" r="4.2" fill={inkColor} />
                <circle cx={mood === 'thinking' ? 76 : 75} cy="56" r="4.2" fill={inkColor} />
                <circle
                  cx={mood === 'thinking' ? 47.4 : 46.4}
                  cy="54.4"
                  r="1.5"
                  fill="#ffffff"
                />
                <circle
                  cx={mood === 'thinking' ? 77.4 : 76.4}
                  cy="54.4"
                  r="1.5"
                  fill="#ffffff"
                />
              </motion.g>
            )}

            {/* Tiny Nose & Mouth */}
            <ellipse cx="60" cy="63" rx="2.8" ry="2" fill={inkColor} />
            {mood === 'happy' || mood === 'celebrate' ? (
              <path
                d="M54,67 Q57,72 60,67 Q63,72 66,67"
                fill="none"
                stroke={inkColor}
                strokeWidth="2"
                strokeLinecap="round"
              />
            ) : mood === 'thinking' ? (
              <circle cx="60" cy="69" r="1.8" fill={inkColor} />
            ) : (
              <path
                d="M55,67 Q57.5,70 60,67 Q62.5,70 65,67"
                fill="none"
                stroke={inkColor}
                strokeWidth="1.9"
                strokeLinecap="round"
              />
            )}

            {/* Thinking Prop: Tiny Folding Fan / Scroll */}
            {mood === 'thinking' && (
              <g transform="translate(15, 72) rotate(-14)">
                <rect
                  x="0"
                  y="0"
                  width="18"
                  height="9"
                  rx="3"
                  fill={furCream}
                  stroke={inkColor}
                  strokeWidth="1.6"
                />
                <line x1="5" y1="0" x2="5" y2="9" stroke={ribbonColor} strokeWidth="1.5" />
                <line x1="13" y1="0" x2="13" y2="9" stroke={ribbonColor} strokeWidth="1.5" />
              </g>
            )}

            {/* Encourage Prop: Gentle Sweatdrop */}
            {mood === 'encourage' && (
              <path
                d="M89,48 C92,52 93,56 89,58 C85,56 86,52 89,48 Z"
                fill="#55adc6"
                stroke={inkColor}
                strokeWidth="1.2"
              />
            )}
          </motion.g>

          {/* Celebrate / Happy Sparkle Petals */}
          {(mood === 'celebrate' || mood === 'happy') && !reduceMotion && (
            <motion.g
              initial={{ opacity: 0, y: 4 }}
              animate={{ opacity: [0.3, 1, 0.3], y: [-2, -8, -2] }}
              transition={{ duration: 1.5, repeat: Infinity, ease: 'easeInOut' }}
            >
              <path d="M18,28 L20,23 L22,28 L27,30 L22,32 L20,37 L18,32 L13,30 Z" fill={ribbonColor} />
              <path d="M100,22 L101.5,18 L103,22 L107,23.5 L103,25 L101.5,29 L100,25 L96,23.5 Z" fill={furShadow} />
            </motion.g>
          )}
        </svg>

        <span className="sr-only">
          <Sparkles className="h-3 w-3" />
        </span>
      </motion.button>
    </aside>
  );
}
