import { useEffect, useState } from 'react';

export interface SpeakOptions {
  rate?: number;
  pitch?: number;
}

function isSpeechSupported(): boolean {
  return (
    typeof window !== 'undefined' &&
    'speechSynthesis' in window &&
    typeof window.speechSynthesis?.speak === 'function' &&
    typeof SpeechSynthesisUtterance !== 'undefined'
  );
}

export function useSpeech() {
  const [speaking, setSpeaking] = useState(false);
  const supported = isSpeechSupported();

  useEffect(() => {
    return () => {
      if (isSpeechSupported()) {
        try {
          window.speechSynthesis.cancel();
        } catch {
          // Ignore cleanup errors
        }
      }
    };
  }, []);

  function stop(): void {
    if (!supported) return;
    try {
      window.speechSynthesis.cancel();
    } catch {
      // Ignore cancel errors
    }
    setSpeaking(false);
  }

  function speak(text: string, options: SpeakOptions = {}): void {
    const trimmed = text.trim();
    if (!trimmed || !supported) return;

    try {
      const synth = window.speechSynthesis;
      synth.cancel();

      const utterance = new SpeechSynthesisUtterance(trimmed);
      utterance.lang = 'ja-JP';
      utterance.rate = options.rate ?? 0.92;
      utterance.pitch = options.pitch ?? 1;

      if (typeof synth.getVoices === 'function') {
        const voices = synth.getVoices();
        const jaVoice =
          voices.find((v) => v.lang.toLowerCase() === 'ja-jp') ??
          voices.find((v) => v.lang.toLowerCase().startsWith('ja'));
        if (jaVoice) {
          utterance.voice = jaVoice;
        }
      }

      utterance.onstart = () => setSpeaking(true);
      utterance.onend = () => setSpeaking(false);
      utterance.onerror = () => setSpeaking(false);

      synth.speak(utterance);
    } catch {
      setSpeaking(false);
    }
  }

  return {
    supported,
    speaking,
    speak,
    stop,
  };
}

export type SpeechController = ReturnType<typeof useSpeech>;
