import * as Speech from 'expo-speech';
import { ExpoSpeechRecognitionModule, useSpeechRecognitionEvent } from 'expo-speech-recognition';
import { useCallback, useRef, useState } from 'react';

const ERRORS: Record<string, string> = {
  'no-speech': 'काही ऐकू आलं नाही. 🎤 दाबून पुन्हा बोला.',
  'speech-timeout': 'काही ऐकू आलं नाही. 🎤 दाबून पुन्हा बोला.',
  'not-allowed': 'Microphone ची परवानगी नाही. फोनच्या Settings → Apps → Setu → Permissions मध्ये Microphone चालू करा.',
  network: 'आवाज ओळखण्यासाठी इंटरनेट लागते. इंटरनेट तपासा.',
  'language-not-supported': 'या फोनवर मराठी voice typing उपलब्ध नाही. Google ॲप अपडेट करा.',
  'service-not-allowed': 'फोनवर Google voice typing उपलब्ध नाही. Google ॲप install/अपडेट करा.',
};

/**
 * Speak-to-type with the phone's own speech recogniser (free, on the device, Marathi).
 * onText gets the words while speaking; onDone gets the final sentence when the person stops.
 */
export function useVoiceInput(onText: (t: string) => void, onDone: (t: string) => void) {
  const [listening, setListening] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const last = useRef('');
  const cancelled = useRef(false);
  // Always call the latest callbacks (they read fresh chat state).
  const cb = useRef({ onText, onDone });
  cb.current = { onText, onDone };

  useSpeechRecognitionEvent('start', () => setListening(true));
  useSpeechRecognitionEvent('end', () => {
    setListening(false);
    const t = last.current.trim();
    last.current = '';
    if (t && !cancelled.current) cb.current.onDone(t);
  });
  useSpeechRecognitionEvent('result', (e) => {
    const t = e.results[0]?.transcript ?? '';
    last.current = t;
    cb.current.onText(t);
  });
  useSpeechRecognitionEvent('error', (e) => {
    setListening(false);
    if (e.error === 'aborted') return;
    setError(ERRORS[e.error] ?? `आवाज ओळखता आला नाही (${e.error}).`);
  });

  const start = useCallback(async () => {
    setError(null);
    Speech.stop();
    try {
      const perm = await ExpoSpeechRecognitionModule.requestPermissionsAsync();
      if (!perm.granted) {
        setError(ERRORS['not-allowed']);
        return;
      }
      if (!ExpoSpeechRecognitionModule.isRecognitionAvailable()) {
        setError(ERRORS['service-not-allowed']);
        return;
      }
      cancelled.current = false;
      last.current = '';
      ExpoSpeechRecognitionModule.start({ lang: 'mr-IN', interimResults: true, continuous: false });
    } catch (e: any) {
      setError(`आवाज ओळखता आला नाही. ${e?.message ?? ''}`);
    }
  }, []);

  /** Stop listening and send what was heard so far. */
  const stop = useCallback(() => ExpoSpeechRecognitionModule.stop(), []);
  /** Stop listening and throw away what was heard. */
  const cancel = useCallback(() => {
    cancelled.current = true;
    ExpoSpeechRecognitionModule.abort();
  }, []);

  return { listening, error, setError, start, stop, cancel };
}

let voiceLang: string | null = null;

/** Marathi voice if the phone has one, otherwise Hindi (reads Devanagari), otherwise the default. */
async function pickLanguage(): Promise<string | undefined> {
  if (voiceLang !== null) return voiceLang || undefined;
  try {
    const voices = await Speech.getAvailableVoicesAsync();
    const has = (p: string) => voices.some((v) => v.language?.toLowerCase().replace('_', '-').startsWith(p));
    voiceLang = has('mr') ? 'mr-IN' : has('hi') ? 'hi-IN' : '';
  } catch {
    voiceLang = 'mr-IN';
  }
  return voiceLang || undefined;
}

/** Plain text for reading aloud: no markdown symbols, IDs read naturally. */
export function speakable(text: string) {
  return text
    .replace(/[*_`#>]/g, '')
    .replace(/^\s*[-•]\s+/gm, '')
    .replace(/\|/g, ', ')
    .replace(/[✓✅]/g, '')
    .replace(/\n{2,}/g, '. ')
    .replace(/\n/g, ', ');
}

export async function speak(text: string, onDone: () => void) {
  Speech.stop();
  const language = await pickLanguage();
  Speech.speak(speakable(text), { language, rate: 0.95, onDone, onStopped: onDone, onError: onDone });
}

export function stopSpeaking() {
  Speech.stop();
}
