export interface AudioLevel {
  level: number; // 0-1 normalized
  db: number; // decibels
  elapsedMs: number; // milliseconds since start
  isVoiceDetected: boolean;
  frameCount?: number;
  state: "listening" | "idle";
}

export interface VoiceFrequencyAPI {
  start(): Promise<void>;
  stop(): Promise<void>;
}
