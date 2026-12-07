// Talks to the Java planner server (server/). Set EXPO_PUBLIC_API_URL to point somewhere else,
// e.g. your computer's address on Wi-Fi when testing on a phone: http://192.168.1.20:8080.
// An empty value means "the same address the app was loaded from" (the server serves the web app).
import type { Choices, Generated, Meal, Plan, Price, Settings, Slot, SwapOption } from './types';

export const API_URL = (process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080').replace(/\/$/, '');
/** Where the server is, for messages. */
export const API_LABEL = API_URL || (typeof window !== 'undefined' && window.location ? window.location.origin : 'this address');

// A hosted server on a free plan sleeps when idle and takes about a minute to wake. While it
// wakes, requests fail or come back as a "starting" page, so keep retrying for a while.
const WAKE_LIMIT_MS = 120_000;
type WakeListener = (waking: boolean) => void;
const wakeListeners = new Set<WakeListener>();
/** Get told when the app is waiting for the server to wake up. */
export function onWaking(fn: WakeListener) {
  wakeListeners.add(fn);
  return () => { wakeListeners.delete(fn); };
}

async function attempt<T>(path: string, body?: unknown): Promise<T> {
  const res = await fetch(API_URL + path, body === undefined ? undefined : {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  const type = res.headers.get('content-type') ?? '';
  if (res.status >= 500 || !type.includes('json')) throw new Waking(`${res.status}`);
  if (!res.ok) throw new Error(`Planner server answered ${res.status} for ${path}`);
  return res.json() as Promise<T>;
}

class Waking extends Error {}

async function call<T>(path: string, body?: unknown): Promise<T> {
  const start = Date.now();
  let waking = false;
  try {
    for (;;) {
      try {
        return await attempt<T>(path, body);
      } catch (e) {
        const retryable = e instanceof Waking || e instanceof TypeError; // TypeError: network error
        if (!retryable || Date.now() - start > WAKE_LIMIT_MS) throw e;
        if (!waking) { waking = true; wakeListeners.forEach(fn => fn(true)); }
        await new Promise(r => setTimeout(r, 3000));
      }
    }
  } finally {
    if (waking) wakeListeners.forEach(fn => fn(false));
  }
}

export type ServerData = {
  meals: Meal[];
  prices: Record<string, Price>;
  blends: unknown[];
  store: { name?: string; address?: string };
  asOf: string;
};

export const api = {
  data: () => call<ServerData>('/api/data'),
  generate: (settings: Settings, have: string[], seed: number) =>
    call<Generated>('/api/plan/generate', { settings, have, seed }),
  derive: (settings: Settings, choices: Choices, have: string[]) =>
    call<Plan>('/api/plan/derive', { settings, choices, have }),
  swaps: (settings: Settings, choices: Choices, have: string[], day: number, slot: Slot, seed: number) =>
    call<SwapOption[]>('/api/plan/swaps', { settings, choices, have, day, slot, seed }),
  swap: (choices: Choices, day: number, slot: Slot, recipeId: string) =>
    call<Choices>('/api/plan/swap', { choices, day, slot, recipeId }),
  move: (settings: Settings, choices: Choices, from: number, to: number) =>
    call<{ choices: Choices; settings: Settings }>('/api/plan/move', { settings, choices, from, to }),
};
