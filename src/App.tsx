import { useEffect, useRef, useState } from 'react';
import { AnimatePresence, MotionConfig, motion } from 'framer-motion';
import { ChibiSensei } from './components/ChibiSensei';
import { DeckSidebar } from './components/DeckSidebar';
import { FlashcardStage } from './components/flashcards/FlashcardStage';
import { HeaderStats } from './components/HeaderStats';
import { JapaneseBackdrop } from './components/JapaneseBackdrop';
import { KanjiInspectorModal } from './components/KanjiInspectorModal';
import { KanjiRushMode } from './components/modes/KanjiRushMode';
import { SentenceClozeMode } from './components/modes/SentenceClozeMode';
import { VocabBrowserMode } from './components/modes/VocabBrowserMode';
import { useSpeech } from './hooks/useSpeech';
import { useStudyStore } from './hooks/useStudyStore';
import type {
  JlptLevel,
  MascotMessage,
  MascotMood,
  StudyMode,
} from './types/kanji';

interface InspectedKanji {
  char: string;
  level?: JlptLevel;
}

const M3_EASE = [0.05, 0.7, 0.1, 1.0] as const;

const PAT_TIPS: MascotMessage[] = [
  { jp: 'コン！毎日5分でも続けよう！', en: 'Consistency beats cramming—even 5 mins counts!' },
  { jp: '書き順を見ると漢字が覚えやすいよ！', en: 'Tip: Click any kanji chip to replay its stroke order.' },
  { jp: '声に出して読むと記憶に残りやすいコン！', en: 'Tip: Press A to hear native Japanese pronunciation.' },
  { jp: '一石二鳥！例文で覚えるのがコツ！', en: 'Try Sentence Forge to practice kanji in context.' },
  { jp: '集中タイム！今日もえらいコン！', en: 'You are doing awesome today—keep going!' },
];

export function App() {
  const store = useStudyStore();
  const speech = useSpeech();

  const [mode, setMode] = useState<StudyMode>('flashcards');
  const [sidebarOpen, setSidebarOpen] = useState<boolean>(() => {
    if (typeof window === 'undefined') return true;
    return window.innerWidth >= 1024;
  });
  const [inspectedKanji, setInspectedKanji] = useState<InspectedKanji | null>(
    null,
  );
  const [mascotMood, setMascotMood] = useState<MascotMood>('idle');
  const [mascotMessage, setMascotMessage] = useState<MascotMessage | null>(null);
  const [patCount, setPatCount] = useState(0);
  const moodTimerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (moodTimerRef.current !== null) {
        window.clearTimeout(moodTimerRef.current);
      }
    };
  }, []);

  const handleMoodChange = (mood: MascotMood, message?: MascotMessage) => {
    if (moodTimerRef.current !== null) {
      window.clearTimeout(moodTimerRef.current);
      moodTimerRef.current = null;
    }
    setMascotMood(mood);
    setMascotMessage(message ?? null);

    if (mood !== 'idle') {
      moodTimerRef.current = window.setTimeout(() => {
        setMascotMood('idle');
        setMascotMessage(null);
      }, 3600);
    }
  };

  const handlePatMascot = () => {
    const tip = PAT_TIPS[patCount % PAT_TIPS.length];
    setPatCount((prev) => prev + 1);
    handleMoodChange(patCount % 3 === 2 ? 'celebrate' : 'happy', tip);
  };

  const handleInspectKanji = (char: string, preferredLevel?: JlptLevel) => {
    setInspectedKanji({ char, level: preferredLevel });
  };

  const handleClozeAnswer = (_cardId: string, isCorrect: boolean) => {
    if (isCorrect) {
      store.addXp(5);
    }
  };

  const handleRushScore = (score: number) => {
    store.recordRushScore(score);
    if (score > 0) {
      store.addXp(Math.max(5, Math.round(score / 10)));
    }
  };

  return (
    <MotionConfig reducedMotion="user">
      <div className="relative min-h-screen bg-bg text-fg">
        <JapaneseBackdrop theme={store.theme} />

        <div className="relative z-10">
          <HeaderStats
            mode={mode}
            onModeChange={setMode}
            sidebarOpen={sidebarOpen}
            onToggleSidebar={() => setSidebarOpen((prev) => !prev)}
            theme={store.theme}
            onToggleTheme={store.toggleTheme}
            xp={store.dailyXp}
            streak={store.streak}
            dueCount={store.dueCount}
            totalSelectedCount={store.activeDeckCards.length}
          />

          <div className="mx-auto flex max-w-[1440px]">
            <DeckSidebar
              isOpen={sidebarOpen}
              onClose={() => setSidebarOpen(false)}
              levelFilter={store.levelFilter}
              selectedChapters={store.selectedChapters}
              studyFilter={store.studyFilter}
              progressMap={store.progressMap}
              starredIds={store.starredIds}
              onSelectLevel={(levelFilter) => store.setFilter({ levelFilter })}
              onSelectChapters={(selectedChapters) =>
                store.setFilter({ selectedChapters })
              }
              onToggleChapter={store.toggleChapter}
              onSelectStudyFilter={(studyFilter) =>
                store.setFilter({ studyFilter })
              }
            />

            <main className="min-w-0 flex-1 px-4 py-6 pb-28 sm:px-6 lg:px-8">
              <AnimatePresence mode="wait">
                <motion.div
                  key={mode}
                  initial={{ opacity: 0, y: 8 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ duration: 0.2, ease: M3_EASE }}
                >
                  {mode === 'flashcards' && (
                    <FlashcardStage
                      activeDeckCards={store.activeDeckCards}
                      studyQueue={store.studyQueue}
                      studyFilter={store.studyFilter}
                      progressMap={store.progressMap}
                      starredSet={store.starredSet}
                      cardDirection={store.cardDirection}
                      furiganaVisible={store.furiganaVisible}
                      kanjiFontStyle={store.kanjiFontStyle}
                      canUndo={store.canUndo}
                      shortcutsDisabled={inspectedKanji !== null}
                      onRateCard={store.rateCard}
                      onUndo={store.undoLastRating}
                      onToggleStar={store.toggleStar}
                      onToggleFurigana={() =>
                        store.setFilter({
                          furiganaVisible: !store.furiganaVisible,
                        })
                      }
                      onChangeDirection={(cardDirection) =>
                        store.setFilter({ cardDirection })
                      }
                      onChangeFontStyle={(kanjiFontStyle) =>
                        store.setFilter({ kanjiFontStyle })
                      }
                      onSelectStudyFilter={(studyFilter) =>
                        store.setFilter({ studyFilter })
                      }
                      onInspectKanji={handleInspectKanji}
                      onSpeak={speech.speak}
                      onMoodChange={handleMoodChange}
                    />
                  )}

                  {mode === 'cloze' && (
                    <SentenceClozeMode
                      cards={store.activeDeckCards}
                      onSpeak={speech.speak}
                      onInspectKanji={handleInspectKanji}
                      onRecordAnswer={handleClozeAnswer}
                      modalOpen={inspectedKanji !== null}
                      kanjiFontStyle={store.kanjiFontStyle}
                      onMoodChange={handleMoodChange}
                    />
                  )}

                  {mode === 'rush' && (
                    <KanjiRushMode
                      cards={store.activeDeckCards}
                      bestScore={store.bestRushScore}
                      onRecordScore={handleRushScore}
                      onSpeak={speech.speak}
                      kanjiFontStyle={store.kanjiFontStyle}
                      onMoodChange={handleMoodChange}
                    />
                  )}

                  {mode === 'browser' && (
                    <VocabBrowserMode
                      cards={store.activeDeckCards}
                      progress={store.progressMap}
                      starredIds={store.starredIds}
                      onToggleStar={store.toggleStar}
                      onSpeak={speech.speak}
                      onInspectKanji={handleInspectKanji}
                      kanjiFontStyle={store.kanjiFontStyle}
                    />
                  )}
                </motion.div>
              </AnimatePresence>
            </main>
          </div>
        </div>

        <ChibiSensei
          mood={mascotMood}
          message={mascotMessage}
          theme={store.theme}
          onPat={handlePatMascot}
        />

        <KanjiInspectorModal
          kanji={inspectedKanji?.char ?? null}
          preferredLevel={inspectedKanji?.level}
          fontStyle={store.kanjiFontStyle}
          onClose={() => setInspectedKanji(null)}
          onSelectKanji={(nextChar) =>
            setInspectedKanji((prev) => ({
              char: nextChar,
              level: prev?.level,
            }))
          }
          onSpeak={speech.speak}
        />
      </div>
    </MotionConfig>
  );
}

export default App;
