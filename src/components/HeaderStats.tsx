import { useEffect, useRef, useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import {
  BookOpen,
  Flame,
  HelpCircle,
  Layers,
  Moon,
  PanelLeft,
  PenLine,
  Sparkles,
  Sun,
  X,
  Zap,
} from 'lucide-react';
import type { StudyMode, ThemeMode } from '../types/kanji';

const M3_EASE = [0.05, 0.7, 0.1, 1.0] as const;

export interface HeaderStatsProps {
  mode: StudyMode;
  onModeChange: (mode: StudyMode) => void;
  sidebarOpen: boolean;
  onToggleSidebar: () => void;
  theme: ThemeMode;
  onToggleTheme: () => void;
  xp: number;
  streak: number;
  dueCount: number;
  totalSelectedCount: number;
}

const MODE_TABS: Array<{
  id: StudyMode;
  label: string;
  shortLabel: string;
  icon: typeof Layers;
}> = [
  { id: 'flashcards', label: 'Flashcards', shortLabel: 'Cards', icon: Layers },
  { id: 'cloze', label: 'Sentence Forge', shortLabel: 'Forge', icon: PenLine },
  { id: 'rush', label: 'Kanji Rush', shortLabel: 'Rush', icon: Zap },
  { id: 'browser', label: 'Vocab Deck', shortLabel: 'Deck', icon: BookOpen },
];

const SHORTCUT_GROUPS = [
  {
    title: 'Flashcards',
    items: [
      { keys: 'Space', desc: 'Flip card' },
      { keys: '← / →', desc: 'Previous / next card (unflipped)' },
      { keys: 'Swipe', desc: 'Next / prev card (unflipped)' },
      { keys: 'Swipe L / R', desc: 'Again / Good (when flipped)' },
      { keys: '1 – 4', desc: 'Rate Again / Hard / Good / Easy' },
      { keys: 'A', desc: 'Speak word audio' },
      { keys: 'F', desc: 'Toggle furigana' },
      { keys: 'S', desc: 'Star / unstar card' },
      { keys: 'Z', desc: 'Undo last rating' },
    ],
  },
  {
    title: 'Sentence Forge',
    items: [
      { keys: '1 – 4', desc: 'Select answer choice' },
      { keys: 'Enter', desc: 'Next sentence' },
      { keys: 'A', desc: 'Replay sentence audio' },
    ],
  },
  {
    title: 'General',
    items: [
      { keys: '?', desc: 'Toggle shortcuts guide' },
      { keys: 'Esc', desc: 'Close modal / popover' },
    ],
  },
];

export function HeaderStats({
  mode,
  onModeChange,
  sidebarOpen,
  onToggleSidebar,
  theme,
  onToggleTheme,
  xp,
  streak,
  dueCount,
  totalSelectedCount,
}: HeaderStatsProps) {
  const [shortcutsOpen, setShortcutsOpen] = useState(false);
  const popoverRef = useRef<HTMLDivElement>(null);
  const reducedMotion = useReducedMotion();

  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      const isInput =
        target &&
        (target.tagName === 'INPUT' ||
          target.tagName === 'TEXTAREA' ||
          target.isContentEditable);
      if (isInput) return;

      if (event.key === '?' && !event.metaKey && !event.ctrlKey) {
        event.preventDefault();
        setShortcutsOpen((prev) => !prev);
      } else if (event.key === 'Escape' && shortcutsOpen) {
        setShortcutsOpen(false);
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [shortcutsOpen]);

  useEffect(() => {
    if (!shortcutsOpen) return;
    const handleClickOutside = (event: MouseEvent) => {
      if (
        popoverRef.current &&
        !popoverRef.current.contains(event.target as Node)
      ) {
        setShortcutsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, [shortcutsOpen]);

  return (
    <header className="sticky top-0 z-30 border-b border-line bg-surface/95 backdrop-blur-sm">
      <div className="mx-auto flex max-w-[1440px] flex-wrap items-center justify-between gap-2 px-3 py-2.5 sm:px-5">
        {/* Left: Sidebar toggle + Brand Hanko */}
        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={onToggleSidebar}
            aria-label={sidebarOpen ? 'Hide deck sidebar' : 'Show deck sidebar'}
            aria-expanded={sidebarOpen}
            className="inline-flex h-9 w-9 items-center justify-center rounded-lg border border-line bg-surface-2/60 text-fg transition hover:border-accent/50 hover:bg-surface-2"
            title="Toggle deck & chapter panel"
          >
            <PanelLeft className="h-4 w-4" />
          </button>

          <div className="flex items-center gap-2.5">
            <div
              aria-hidden="true"
              className="flex h-9 w-9 shrink-0 items-center justify-center rounded-md border-2 border-accent bg-accent font-brush text-xl font-bold text-white shadow-xs"
            >
              漢
            </div>
            <div className="leading-tight">
              <div className="flex items-center gap-1.5">
                <span className="font-decol text-base font-bold tracking-tight text-fg sm:text-lg">
                  <span className="mr-1.5">漢字道場</span>
                  <span aria-hidden="true" className="mr-1.5 text-muted">·</span>
                  <span>Kanji Dojo</span>
                </span>
                <span className="hidden rounded border border-line bg-surface-2 px-1.5 py-0.5 font-mono text-[10px] font-medium uppercase tracking-wider text-muted sm:inline-block">
                  N3 · N4
                </span>
              </div>
              <p className="hidden text-[11px] text-muted sm:block">
                漢字カード · Spaced Repetition
              </p>
            </div>
          </div>
        </div>

        {/* Center: Mode Navigation Tabs */}
        <nav
          aria-label="Study modes"
          className="order-3 flex w-full items-center gap-1 overflow-x-auto rounded-lg border border-line bg-bg/80 p-1 lg:order-2 lg:w-auto"
        >
          <div role="tablist" aria-label="Study modes" className="flex w-full items-center gap-1">
            {MODE_TABS.map((tab) => {
              const Icon = tab.icon;
              const isActive = mode === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  aria-selected={isActive}
                  onClick={() => onModeChange(tab.id)}
                  className={`relative flex flex-1 items-center justify-center gap-1.5 whitespace-nowrap rounded-md px-2.5 py-1.5 text-xs font-medium transition-colors sm:px-3 sm:text-sm lg:flex-initial ${
                    isActive
                      ? 'text-fg'
                      : 'text-muted hover:text-fg'
                  }`}
                >
                  {isActive && (
                    <motion.span
                      layoutId="active-mode-pill"
                      transition={
                        reducedMotion
                          ? { duration: 0.01 }
                          : { duration: 0.24, ease: M3_EASE }
                      }
                      className="absolute inset-0 rounded-md border border-line bg-surface shadow-xs"
                    />
                  )}
                  <span className="relative z-10 flex items-center gap-1.5">
                    <Icon
                      className={`h-3.5 w-3.5 shrink-0 ${
                        isActive ? 'text-accent' : 'text-muted'
                      }`}
                    />
                    <span className="hidden sm:inline">{tab.label}</span>
                    <span className="sm:hidden">{tab.shortLabel}</span>
                  </span>
                </button>
              );
            })}
          </div>
        </nav>

        {/* Right: Stats + Theme + Shortcuts */}
        <div className="order-2 flex items-center gap-1.5 sm:gap-2 lg:order-3">
          <div
            className="flex items-center gap-1.5 rounded-lg border border-line bg-bg/70 px-2.5 py-1.5 text-xs tabular-nums sm:gap-3"
            aria-label="Study statistics"
          >
            <span
              className="inline-flex items-center gap-1 font-medium text-fg"
              title="Total XP earned"
            >
              <Sparkles className="h-3.5 w-3.5 text-accent" />
              <span>{xp}</span>
              <span className="hidden text-muted sm:inline">XP</span>
            </span>

            <span className="h-3.5 w-px bg-line" aria-hidden="true" />

            <span
              className="inline-flex items-center gap-1 font-medium text-fg"
              title="Daily study streak"
            >
              <Flame className="h-3.5 w-3.5 text-warn" />
              <span>{streak}d</span>
            </span>

            <span className="h-3.5 w-px bg-line" aria-hidden="true" />

            <span
              className="inline-flex items-center gap-1 font-medium text-indigo"
              title={`${dueCount} due out of ${totalSelectedCount} selected cards`}
            >
              <span>{dueCount}</span>
              <span className="text-muted">due</span>
            </span>
          </div>

          <button
            type="button"
            onClick={onToggleTheme}
            aria-label={
              theme === 'light'
                ? 'Switch to Sumi dark mode'
                : 'Switch to Paper & Ink light mode'
            }
            title={
              theme === 'light'
                ? 'Switch to Sumi dark mode'
                : 'Switch to Paper & Ink light mode'
            }
            className="inline-flex h-9 w-9 items-center justify-center rounded-lg border border-line bg-surface-2/60 text-fg transition hover:border-accent/50 hover:bg-surface-2"
          >
            {theme === 'light' ? (
              <Moon className="h-4 w-4" />
            ) : (
              <Sun className="h-4 w-4 text-warn" />
            )}
          </button>

          <div className="relative" ref={popoverRef}>
            <button
              type="button"
              onClick={() => setShortcutsOpen((prev) => !prev)}
              aria-label="Keyboard shortcuts"
              aria-expanded={shortcutsOpen}
              aria-haspopup="dialog"
              title="Keyboard shortcuts (?)"
              className={`inline-flex h-9 w-9 items-center justify-center rounded-lg border transition ${
                shortcutsOpen
                  ? 'border-accent bg-accent-soft text-accent'
                  : 'border-line bg-surface-2/60 text-fg hover:border-accent/50 hover:bg-surface-2'
              }`}
            >
              <HelpCircle className="h-4 w-4" />
            </button>

            {shortcutsOpen && (
              <div
                role="dialog"
                aria-label="Keyboard shortcuts"
                className="absolute right-0 top-11 z-50 w-80 rounded-xl border border-line bg-surface p-4 shadow-lg sm:w-[22rem]"
              >
                <div className="mb-3 flex items-center justify-between border-b border-line pb-2">
                  <span className="font-serif text-sm font-bold text-fg">
                    Keyboard Shortcuts
                  </span>
                  <button
                    type="button"
                    onClick={() => setShortcutsOpen(false)}
                    aria-label="Close shortcuts"
                    className="rounded p-1 text-muted hover:bg-surface-2 hover:text-fg"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                </div>

                <div className="space-y-3">
                  {SHORTCUT_GROUPS.map((group) => (
                    <div key={group.title}>
                      <h3 className="mb-1.5 text-[11px] font-semibold uppercase tracking-wider text-muted">
                        {group.title}
                      </h3>
                      <ul className="space-y-1">
                        {group.items.map((item) => (
                          <li
                            key={`${group.title}-${item.keys}`}
                            className="flex items-center justify-between gap-2 text-xs"
                          >
                            <span className="text-fg">{item.desc}</span>
                            <kbd className="shrink-0 rounded border border-line bg-surface-2 px-1.5 py-0.5 font-mono text-[11px] font-medium text-fg">
                              {item.keys}
                            </kbd>
                          </li>
                        ))}
                      </ul>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        </div>
      </div>
    </header>
  );
}
