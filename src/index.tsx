import { useEffect, useRef, useState } from 'react';
import {
  NativeModules,
  NativeEventEmitter,
  Platform,
  AccessibilityInfo,
} from 'react-native';

import type { AudioLevel } from './types';

const LINKING_ERROR =
  `The package 'react-native-voice-frequency' doesn't seem to be linked. Make sure:\n\n` +
  Platform.select({ ios: "- You have run 'pod install'\n", default: '' }) +
  "- You rebuilt the app after installing the package\n" +
  "- You are not using Expo Go\n";

// Use NativeModules instead of TurboModuleRegistry
const VoiceFrequencyModule = NativeModules.VoiceFrequency
  ? NativeModules.VoiceFrequency
  : new Proxy(
    {},
    {
      get() {
        throw new Error(LINKING_ERROR);
      },
    }
  );

const eventEmitter = new NativeEventEmitter(VoiceFrequencyModule);

// Export the API
export const VoiceFrequency = {
  start: async (): Promise<void> => {
    return VoiceFrequencyModule.start();
  },
  stop: async (): Promise<void> => {
    return VoiceFrequencyModule.stop();
  },
  multiply: async (a: number, b: number): Promise<number> => {
    return VoiceFrequencyModule.multiply(a, b);
  },
};

// The main hook
export function useVoiceFrequency() {
  const [isListening, setIsListening] = useState(false);
  const [audioLevel, setAudioLevel] = useState<AudioLevel>({
    level: 0,
    db: -100,
    elapsedMs: 0,
    isVoiceDetected: false,
    frameCount: 0,
    state: 'idle',
  });
  const [error, setError] = useState<string | null>(null);

  const listenerRef = useRef<any>(null);
  const prevVoice = useRef(false);

  useEffect(() => {
    // Subscribe to events
    listenerRef.current = eventEmitter.addListener(
      'VF_AUDIO_LEVEL',
      (e: AudioLevel) => setAudioLevel(e)
    );

    return () => {
      listenerRef.current?.remove();
      VoiceFrequency.stop().catch(() => { });
      setIsListening(false);
    };
  }, []);

  // Accessibility announce start/stop
  useEffect(() => {
    if (isListening) {
      AccessibilityInfo.announceForAccessibility(
        'Voice recording started. Listening for your input.'
      );
    } else if (audioLevel.state === 'idle') {
      AccessibilityInfo.announceForAccessibility('Voice recording stopped.');
    }
  }, [isListening, audioLevel.state]);

  // Accessibility announce voice transition
  useEffect(() => {
    if (isListening && audioLevel.isVoiceDetected && !prevVoice.current) {
      AccessibilityInfo.announceForAccessibility('Voice detected');
    }
    prevVoice.current = audioLevel.isVoiceDetected;
  }, [audioLevel.isVoiceDetected, isListening]);

  const start = async () => {
    try {
      setError(null);
      await VoiceFrequency.start();
      setIsListening(true);
    } catch (err: any) {
      setError(err.message);
      setIsListening(false);
    }
  };

  const stop = async () => {
    try {
      await VoiceFrequency.stop();
      setIsListening(false);
    } catch { }
  };

  const formattedTime = () => {
    const s = Math.floor(audioLevel.elapsedMs / 1000);
    return `${Math.floor(s / 60)
      .toString()
      .padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}`;
  };

  return {
    isListening,
    audioLevel,
    error,
    start,
    stop,
    formattedTime: formattedTime(),
  };
}

// Export types
export type { AudioLevel };