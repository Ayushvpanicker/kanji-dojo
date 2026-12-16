import '@testing-library/jest-dom/vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from '../App';
import { FlashcardStage } from '../components/flashcards/FlashcardStage';
import { VOCAB_CARDS } from '../data';
import { STORAGE_KEY } from '../hooks/useStudyStore';

function dispatchPointer(
  target: Element,
  type: 'pointerdown' | 'pointermove' | 'pointerup' | 'pointercancel',
  coords: { pointerId?: number; clientX: number; clientY: number; pointerType?: string },
) {
  const event = new MouseEvent(type, {
    bubbles: true,
    cancelable: true,
    clientX: coords.clientX,
    clientY: coords.clientY,
    button: 0,
  });
  Object.defineProperty(event, 'pointerId', { value: coords.pointerId ?? 1 });
  Object.defineProperty(event, 'pointerType', { value: coords.pointerType ?? 'touch' });
  fireEvent(target, event);
}

describe('Kanji Dojo App & FlashcardStage UI', () => {
  beforeEach(() => {
    window.localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('renders App with brand header, stats, and initial flashcard stage', () => {
    render(<App />);

    expect(screen.getByText('Kanji Dojo')).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Flashcard study area' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /^reveal answer/i })).toBeInTheDocument();
    expect(screen.getByText(/^Card 1 \//)).toBeInTheDocument();
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
  });

  it('flips a flashcard, shows SM-2 rating buttons, rates Good, and supports Undo', () => {
    render(<App />);

    const cardSurface = screen.getByRole('button', { name: /flashcard front/i });
    expect(cardSurface).toHaveAttribute('data-flipped', 'false');

    fireEvent.click(screen.getByRole('button', { name: /^reveal answer/i }));
    expect(cardSurface).toHaveAttribute('data-flipped', 'true');

    const backReading = screen.getByTestId('flashcard-back-reading');
    expect(backReading).toBeInTheDocument();
    expect(backReading.className).toContain('text-2xl');
    expect(backReading.className).toContain('sm:text-3xl');

    const ratingGroup = screen.getByRole('group', { name: 'SRS rating buttons' });
    expect(within(ratingGroup).getByText('Again')).toBeInTheDocument();
    expect(within(ratingGroup).getByText('Hard')).toBeInTheDocument();
    expect(within(ratingGroup).getByText('Good')).toBeInTheDocument();
    expect(within(ratingGroup).getByText('Easy')).toBeInTheDocument();

    fireEvent.click(within(ratingGroup).getByRole('button', { name: /good/i }));

    expect(screen.getByText('1 reviewed')).toBeInTheDocument();
    const stats = screen.getByLabelText('Study statistics');
    expect(within(stats).getByText('10')).toBeInTheDocument();
    expect(cardSurface).toHaveAttribute('data-flipped', 'false');

    // Undo restores previous XP & reviewed count
    fireEvent.click(screen.getByRole('button', { name: /undo last rating/i }));
    expect(screen.getByText('0 reviewed')).toBeInTheDocument();
    expect(within(stats).getByText('0')).toBeInTheDocument();
  });

  it('opens KanjiInspectorModal from a kanji chip and closes on Escape', () => {
    render(<App />);

    fireEvent.click(screen.getByRole('button', { name: /^reveal answer/i }));
    const kanjiHeading = screen.getByText('Kanji Breakdown (click for stroke order)');
    const chipContainer = kanjiHeading.nextElementSibling as HTMLElement;
    const firstChip = within(chipContainer).getAllByRole('button')[0];
    fireEvent.click(firstChip);

    const dialog = screen.getByRole('dialog');
    expect(dialog).toBeInTheDocument();

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('switches cleanly between Flashcards, Sentence Forge, Kanji Rush, and Vocab Deck modes', () => {
    render(<App />);

    // Sentence Forge
    fireEvent.click(screen.getByRole('tab', { name: /sentence forge/i }));
    expect(screen.getByRole('heading', { name: 'Sentence Forge' })).toBeInTheDocument();
    const choicesGroup = screen.getByRole('group', { name: 'Answer choices' });
    expect(within(choicesGroup).getAllByRole('button')).toHaveLength(4);

    // Kanji Rush
    fireEvent.click(screen.getByRole('tab', { name: /kanji rush/i }));
    expect(screen.getByRole('heading', { name: 'Kanji Rush' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /60s blitz/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /chill/i })).toBeInTheDocument();
    expect(screen.getByText('Vocab Word')).toBeInTheDocument();
    expect(screen.getByText('Reading & Meaning')).toBeInTheDocument();

    // Vocab Deck
    fireEvent.click(screen.getByRole('tab', { name: /vocab deck/i }));
    expect(screen.getByRole('heading', { name: 'Vocab Deck Explorer' })).toBeInTheDocument();
    const searchInput = screen.getByRole('searchbox', { name: 'Search vocabulary' });
    fireEvent.change(searchInput, { target: { value: 'zzzz-no-match-xyz' } });
    expect(screen.getByText('No matching vocabulary found')).toBeInTheDocument();

    // Back to Flashcards
    fireEvent.click(screen.getByRole('tab', { name: /flashcards/i }));
    expect(screen.getByRole('region', { name: 'Flashcard study area' })).toBeInTheDocument();
  });

  it('toggles between Paper & Ink light mode and Sumi dark mode and persists to localStorage', () => {
    render(<App />);

    expect(document.documentElement.getAttribute('data-theme')).toBe('light');

    const toggleToDark = screen.getByRole('button', { name: 'Switch to Sumi dark mode' });
    fireEvent.click(toggleToDark);

    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(screen.getByRole('button', { name: 'Switch to Paper & Ink light mode' })).toBeInTheDocument();

    const persisted = JSON.parse(window.localStorage.getItem(STORAGE_KEY) || '{}');
    expect(persisted.theme).toBe('dark');
  });

  it('supports FlashcardStage keyboard shortcuts (Space to flip, 4 for Easy, S to star, F for furigana)', () => {
    const sampleCards = VOCAB_CARDS.slice(0, 3);
    const onRateCard = vi.fn();
    const onUndo = vi.fn(() => null);
    const onToggleStar = vi.fn();
    const onToggleFurigana = vi.fn();
    const onChangeDirection = vi.fn();
    const onSelectStudyFilter = vi.fn();
    const onInspectKanji = vi.fn();
    const onSpeak = vi.fn();

    render(
      <FlashcardStage
        activeDeckCards={sampleCards}
        studyQueue={sampleCards}
        studyFilter="due"
        progressMap={{}}
        starredSet={new Set()}
        cardDirection="jp-to-en"
        furiganaVisible={true}
        canUndo={false}
        onRateCard={onRateCard}
        onUndo={onUndo}
        onToggleStar={onToggleStar}
        onToggleFurigana={onToggleFurigana}
        onChangeDirection={onChangeDirection}
        onSelectStudyFilter={onSelectStudyFilter}
        onInspectKanji={onInspectKanji}
        onSpeak={onSpeak}
      />,
    );

    const cardSurface = screen.getByRole('button', { name: /flashcard front/i });
    expect(cardSurface).toHaveAttribute('data-flipped', 'false');

    fireEvent.keyDown(window, { key: ' ', code: 'Space' });
    expect(cardSurface).toHaveAttribute('data-flipped', 'true');

    fireEvent.keyDown(window, { key: '4' });
    expect(onRateCard).toHaveBeenCalledWith(sampleCards[0].id, 4);

    fireEvent.keyDown(window, { key: 's' });
    expect(onToggleStar).toHaveBeenCalledWith(sampleCards[0].id);

    fireEvent.keyDown(window, { key: 'f' });
    expect(onToggleFurigana).toHaveBeenCalledTimes(1);
  });

  it('renders JapaneseBackdrop and updates theme mode attribute on theme toggle', () => {
    render(<App />);

    const backdrop = screen.getByTestId('japanese-backdrop');
    expect(backdrop).toBeInTheDocument();
    expect(backdrop).toHaveAttribute('aria-hidden', 'true');
    expect(backdrop).toHaveAttribute('data-theme-mode', 'light');

    fireEvent.click(screen.getByRole('button', { name: 'Switch to Sumi dark mode' }));
    expect(backdrop).toHaveAttribute('data-theme-mode', 'dark');
  });

  it('renders ChibiSensei mascot, responds to pat clicks, and supports minimize/expand', () => {
    render(<App />);

    const mascotAside = screen.getByLabelText('Kon-sensei study mascot');
    expect(mascotAside).toHaveAttribute('data-mood', 'idle');

    const patButton = screen.getByTestId('chibi-sensei-button');
    fireEvent.click(patButton);

    expect(mascotAside).toHaveAttribute('data-mood', 'happy');
    expect(
      screen.getByText('Consistency beats cramming—even 5 mins counts!'),
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Minimize Kon-sensei mascot' }));
    expect(screen.queryByTestId('chibi-sensei-button')).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Expand Kon-sensei mascot' }));
    expect(screen.getByTestId('chibi-sensei-button')).toBeInTheDocument();
  });

  it('switches Japanese font style between Mincho, Brush, and Maru and persists selection', () => {
    render(<App />);

    const wordHeading = screen.getByTestId('flashcard-word');
    expect(wordHeading.className).toContain('font-serif');

    const fontGroup = screen.getByRole('group', { name: 'Japanese font style' });
    const brushBtn = within(fontGroup).getByRole('button', { name: /brush/i });
    const maruBtn = within(fontGroup).getByRole('button', { name: /maru/i });
    const minchoBtn = within(fontGroup).getByRole('button', { name: /mincho/i });

    fireEvent.click(brushBtn);
    expect(wordHeading.className).toContain('font-brush');
    expect(brushBtn).toHaveAttribute('aria-pressed', 'true');

    let persisted = JSON.parse(window.localStorage.getItem(STORAGE_KEY) || '{}');
    expect(persisted.kanjiFontStyle).toBe('brush');

    fireEvent.click(maruBtn);
    expect(wordHeading.className).toContain('font-maru');
    expect(maruBtn).toHaveAttribute('aria-pressed', 'true');

    persisted = JSON.parse(window.localStorage.getItem(STORAGE_KEY) || '{}');
    expect(persisted.kanjiFontStyle).toBe('maru');

    fireEvent.click(minchoBtn);
    expect(wordHeading.className).toContain('font-serif');
    expect(minchoBtn).toHaveAttribute('aria-pressed', 'true');
  });

  it('swipes unflipped cards left/right to navigate without flipping, and supports small taps', () => {
    render(<App />);

    const swipeSurface = screen.getByTestId('flashcard-swipe-surface');
    const cardSurface = screen.getByRole('button', { name: /flashcard front/i });
    expect(screen.getByText(/^Card 1 \//)).toBeInTheDocument();
    expect(cardSurface).toHaveAttribute('data-flipped', 'false');

    // Swipe left >= 90px advances to Card 2 without flipping even if a click follows
    dispatchPointer(swipeSurface, 'pointerdown', { pointerId: 1, clientX: 240, clientY: 120 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 1, clientX: 180, clientY: 122 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 1, clientX: 110, clientY: 124 });
    dispatchPointer(swipeSurface, 'pointerup', { pointerId: 1, clientX: 110, clientY: 124 });
    fireEvent.click(cardSurface);

    expect(screen.getByText(/^Card 2 \//)).toBeInTheDocument();
    expect(cardSurface).toHaveAttribute('data-flipped', 'false');

    // Swipe right >= 90px returns to Card 1 without flipping
    dispatchPointer(swipeSurface, 'pointerdown', { pointerId: 2, clientX: 100, clientY: 120 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 2, clientX: 170, clientY: 120 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 2, clientX: 230, clientY: 120 });
    dispatchPointer(swipeSurface, 'pointerup', { pointerId: 2, clientX: 230, clientY: 120 });

    expect(screen.getByText(/^Card 1 \//)).toBeInTheDocument();
    expect(cardSurface).toHaveAttribute('data-flipped', 'false');

    // Small pointer tap (< 8px movement) still flips the card on click
    dispatchPointer(cardSurface, 'pointerdown', { pointerId: 3, clientX: 200, clientY: 120 });
    dispatchPointer(cardSurface, 'pointermove', { pointerId: 3, clientX: 203, clientY: 121 });
    dispatchPointer(cardSurface, 'pointerup', { pointerId: 3, clientX: 203, clientY: 121 });
    fireEvent.click(cardSurface);

    expect(cardSurface).toHaveAttribute('data-flipped', 'true');
  });

  it('swipes flipped cards right to rate Good and left to rate Again', () => {
    render(<App />);

    const swipeSurface = screen.getByTestId('flashcard-swipe-surface');
    const cardSurface = screen.getByRole('button', { name: /flashcard front/i });
    const stats = screen.getByLabelText('Study statistics');

    fireEvent.click(screen.getByRole('button', { name: /^reveal answer/i }));
    expect(cardSurface).toHaveAttribute('data-flipped', 'true');

    dispatchPointer(swipeSurface, 'pointerdown', { pointerId: 1, clientX: 100, clientY: 100 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 1, clientX: 160, clientY: 100 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 1, clientX: 230, clientY: 100 });
    dispatchPointer(swipeSurface, 'pointerup', { pointerId: 1, clientX: 230, clientY: 100 });

    expect(screen.getByText('1 reviewed')).toBeInTheDocument();
    expect(within(stats).getByText('10')).toBeInTheDocument();
    expect(cardSurface).toHaveAttribute('data-flipped', 'false');

    fireEvent.click(screen.getByRole('button', { name: /^reveal answer/i }));
    expect(cardSurface).toHaveAttribute('data-flipped', 'true');

    dispatchPointer(swipeSurface, 'pointerdown', { pointerId: 2, clientX: 240, clientY: 100 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 2, clientX: 170, clientY: 100 });
    dispatchPointer(swipeSurface, 'pointermove', { pointerId: 2, clientX: 110, clientY: 100 });
    dispatchPointer(swipeSurface, 'pointerup', { pointerId: 2, clientX: 110, clientY: 100 });

    expect(screen.getByText('2 reviewed')).toBeInTheDocument();
    expect(within(stats).getByText('12')).toBeInTheDocument();
  });

  it('navigates between unflipped cards with ArrowRight and ArrowLeft shortcuts', () => {
    render(<App />);

    expect(screen.getByText(/^Card 1 \//)).toBeInTheDocument();

    fireEvent.keyDown(window, { key: 'ArrowRight' });
    expect(screen.getByText(/^Card 2 \//)).toBeInTheDocument();

    fireEvent.keyDown(window, { key: 'ArrowLeft' });
    expect(screen.getByText(/^Card 1 \//)).toBeInTheDocument();
  });
});
