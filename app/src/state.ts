import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import AsyncStorage from '@react-native-async-storage/async-storage';
import type { Choices, Pin, Plan, PriceFixes, Settings, Slot } from './types';
import { data, suggestedBudget } from './data';
import { planner } from './planner';

const KEY = 'mealplan:v1';

export type Saved = {
  settings: Settings;
  choices: Choices | null; // null until the first plan is made
  have: string[]; // price keys you already have ("!key" = a pantry basic you need to buy)
  checked: string[]; // grocery items ticked off in the store
  seed: number;
  setupDone: boolean;
  planFor: { people: number; slots: Settings['slots'] } | null; // what the current plan was made for
  favorites: string[]; // recipe ids, planned more often
  ruledOut: string[]; // recipe ids never to plan or suggest
  recent: string[][]; // recipe ids in the plans before this one, newest first, so the next is different
  pins: Pin[]; // meals that have to be in the next plan; cleared once it's made
  priceFixes: PriceFixes; // prices corrected on the grocery list, kept from week to week
  notices: string[]; // what the planner said about the pins in the current plan
};

export function defaultSettings(people = 2, budget = 120): Settings {
  return {
    people, budget, easy: false,
    slots: { breakfast: Array(7).fill(true), lunch: Array(7).fill(true), dinner: Array(7).fill(true) },
  };
}

/** Why the saved plan no longer matches the week, or null if it's fine. */
export function staleReason(v: Saved): string | null {
  if (!v.choices) return null;
  if (v.planFor && v.planFor.people !== v.settings.people) {
    return `This plan was made for ${v.planFor.people} ${v.planFor.people === 1 ? 'person' : 'people'}.`;
  }
  if (v.planFor && JSON.stringify(v.planFor.slots) !== JSON.stringify(v.settings.slots)) {
    return 'You changed which meals to plan.';
  }
  const ids = new Set(data.meals.map(m => m.id));
  for (const slot of ['breakfast', 'lunch', 'dinner'] as Slot[]) {
    for (let d = 0; d < 7; d++) {
      if (!v.settings.slots[slot][d]) continue;
      const id = v.choices[slot][d];
      if (!id || !ids.has(id)) return 'Some meals in this plan aren’t available anymore.';
    }
  }
  return null;
}

const initial = (): Saved => ({
  settings: defaultSettings(2, suggestedBudget[2]),
  choices: null, have: [], checked: [], seed: 1, setupDone: false, planFor: null,
  favorites: [], ruledOut: [], recent: [], pins: [], priceFixes: {}, notices: [],
});

/** How many plans back to avoid repeating meals from, counting the current one. */
const REMEMBER_PLANS = 2;

const swapFlags = (a: boolean[], from: number, to: number) => {
  const b = a.slice();
  [b[from], b[to]] = [b[to], b[from]];
  return b;
};

export function useApp() {
  const [saved, setSaved] = useState<Saved>(initial);
  const savedRef = useRef(saved);
  useEffect(() => { savedRef.current = saved; }, [saved]);
  const [storageLoaded, setStorageLoaded] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [plan, setPlan] = useState<Plan | null>(null);
  const first = useRef(true);

  const fail = (e: unknown) =>
    setError(`Something went wrong while planning. (${e instanceof Error ? e.message : String(e)})`);

  useEffect(() => {
    AsyncStorage.getItem(KEY)
      .then(raw => { if (raw) setSaved({ ...initial(), ...JSON.parse(raw) }); })
      .catch(() => {})
      .finally(() => setStorageLoaded(true));
  }, []);

  useEffect(() => {
    if (!storageLoaded) return;
    if (first.current) { first.current = false; return; }
    AsyncStorage.setItem(KEY, JSON.stringify(saved)).catch(() => {});
  }, [saved, storageLoaded]);

  // work out the full plan whenever the week changes; ignore answers that arrive late
  const planRequest = useRef(0);
  useEffect(() => {
    if (!saved.choices) return;
    const id = ++planRequest.current;
    planner.derive(saved.settings, saved.choices, saved.have, saved.priceFixes)
      .then(p => { if (id === planRequest.current) { setPlan(p); setError(null); } })
      .catch(e => { if (id === planRequest.current) fail(e); });
  }, [saved.choices, saved.settings, saved.have, saved.priceFixes]);

  const have = useMemo(() => new Set(saved.have), [saved.have]);

  // the plan before the last "new plan", so it can be undone (not saved between visits)
  const [undo, setUndo] = useState<Pick<Saved, 'choices' | 'checked' | 'planFor' | 'seed' | 'recent' | 'pins' | 'notices'> | null>(null);
  // editing the week can make the notices wrong ("$4 over budget"), so edits clear them
  const setSettings = useCallback((s: Settings) => setSaved(v => ({ ...v, settings: s, notices: [] })), []);

  const makePlan = useCallback(async () => {
    const v = savedRef.current;
    const seed = (v.seed * 7919 + 17) % 1000003;
    const recent = v.choices
      ? [[...new Set(Object.values(v.choices).flat().filter(id => id !== null))], ...v.recent].slice(0, REMEMBER_PLANS) : v.recent;
    setBusy(true);
    try {
      const g = await planner.generate(v.settings, v.have, seed, v.favorites, recent.flat(), v.pins, v.priceFixes, v.ruledOut);
      setUndo(v.choices ? { choices: v.choices, checked: v.checked, planFor: v.planFor, seed: v.seed, recent: v.recent, pins: v.pins, notices: v.notices } : null);
      setSaved(cur => ({
        ...cur, seed, recent, choices: g.choices, checked: [], setupDone: true, pins: [], notices: g.notices ?? [],
        planFor: { people: v.settings.people, slots: v.settings.slots },
      }));
      setPlan(g.plan);
      setError(null);
    } catch (e) {
      fail(e);
    } finally {
      setBusy(false);
    }
  }, []);

  const undoPlan = useCallback(() => {
    if (!undo) return;
    setSaved(v => ({ ...v, ...undo, settings: undo.planFor ? { ...v.settings, people: undo.planFor.people, slots: undo.planFor.slots } : v.settings }));
    setUndo(null);
  }, [undo]);
  const clearUndo = useCallback(() => setUndo(null), []);

  const swap = useCallback(async (day: number, slot: Slot, recipeId: string) => {
    const v = savedRef.current;
    if (!v.choices) return;
    setUndo(null);
    try {
      const choices = await planner.swap(v.choices, day, slot, recipeId);
      setSaved(cur => ({ ...cur, choices, notices: [] }));
    } catch (e) { fail(e); }
  }, []);

  const move = useCallback(async (from: number, to: number) => {
    const v = savedRef.current;
    if (!v.choices || from === to) return;
    try {
      const r = await planner.move(v.settings, v.choices, from, to);
      // moving a dinner onto a night off is part of the plan, not a change to the week
      const planFor = v.planFor ? { ...v.planFor, slots: { ...v.planFor.slots, dinner: swapFlags(v.planFor.slots.dinner, from, to) } } : null;
      setSaved(cur => ({ ...cur, choices: r.choices, settings: r.settings, planFor, notices: [] }));
    } catch (e) { fail(e); }
  }, []);

  const toggle = (list: 'have' | 'checked', key: string) =>
    setSaved(v => ({ ...v, [list]: v[list].includes(key) ? v[list].filter(k => k !== key) : [...v[list], key] }));

  const favorites = useMemo(() => new Set(saved.favorites), [saved.favorites]);
  // a recipe can't be both wanted and ruled out, so choosing one clears the other
  const without = (list: string[], id: string) => list.filter(x => x !== id);
  const ruleOut = (id: string) =>
    setSaved(v => ({
      ...v, ruledOut: [...without(v.ruledOut, id), id], favorites: without(v.favorites, id), pins: v.pins.filter(p => p.recipeId !== id),
    }));
  const allow = (id: string) => setSaved(v => ({ ...v, ruledOut: without(v.ruledOut, id) }));
  const toggleFavorite = (id: string) =>
    setSaved(v => ({ ...v, ruledOut: without(v.ruledOut, id), favorites: v.favorites.includes(id) ? v.favorites.filter(f => f !== id) : [...v.favorites, id] }));

  /** Pin a recipe into the next plan, or change the day of one that's already pinned. */
  const setPin = (recipeId: string, day: number | null) =>
    setSaved(v => ({
      ...v, ruledOut: without(v.ruledOut, recipeId), pins: v.pins.some(p => p.recipeId === recipeId)
        ? v.pins.map(p => (p.recipeId === recipeId ? { recipeId, day } : p)) : [...v.pins, { recipeId, day }],
    }));
  const unpin = (recipeId: string) => setSaved(v => ({ ...v, pins: v.pins.filter(p => p.recipeId !== recipeId) }));

  /** Correct what a package costs, or pass null to go back to the price we came with. */
  const fixPrice = (key: string, price: number | null) =>
    setSaved(v => {
      const priceFixes = { ...v.priceFixes };
      if (price === null) delete priceFixes[key]; else priceFixes[key] = price;
      return { ...v, priceFixes, notices: [] };
    });

  const reset = useCallback(() => setSaved(initial()), []);

  return {
    loaded: storageLoaded, error, clearError: () => setError(null), busy,
    saved, plan: saved.choices ? plan : null, have, setSettings, makePlan, swap, move, reset, undo: !!undo, undoPlan, clearUndo,
    stale: staleReason(saved),
    favorites, toggleFavorite, ruleOut, allow, setPin, unpin, fixPrice, clearNotices: () => setSaved(v => ({ ...v, notices: [] })),
    toggleHave: (k: string) => { toggle('have', k); setSaved(v => ({ ...v, notices: [] })); },
    toggleChecked: (k: string) => toggle('checked', k),
  };
}
export type App = ReturnType<typeof useApp>;
