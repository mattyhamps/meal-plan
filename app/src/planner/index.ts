// The planner itself is Java (planner/ at the top of the repo), compiled to JavaScript so it runs right here on the device.
// `./mvnw package` in that folder makes everything in generated/ (not committed).
import * as generated from './generated/planner.js';
import meals from './generated/meals.json';
import prices from './generated/prices.json';
import type { Choices, Generated, Pin, Plan, PriceFixes, Settings, Slot, SwapOption } from '../types';

/** The functions BrowserPlanner.java exports: JSON text in, JSON text out. */
type Fn = (request: string) => string;
const java = generated as unknown as {
  load: (meals: string, prices: string) => string;
  generate: Fn; derive: Fn; swaps: Fn; swap: Fn; move: Fn;
};

const loaded: { basics: string[]; plannable: string[] } = JSON.parse(java.load(JSON.stringify(meals), JSON.stringify(prices)));
const basics = new Set(loaded.basics);
const plannable = new Set(loaded.plannable);

/** Is this price key a pantry basic (listed, but not counted unless marked needed)? */
export const isBasicKey = (key: string) => basics.has(key);

/** Can the planner put this recipe in a week? Big batch recipes can't be planned yet. */
export const isPlannable = (id: string) => plannable.has(id);

/**
 * Planning blocks the screen while it runs (making a week can take a second or more on a phone),
 * so let the app draw first, e.g. the "Planning…" button.
 */
async function call<T>(fn: Fn, request: object): Promise<T> {
  await new Promise(r => setTimeout(r, 30));
  return JSON.parse(fn(JSON.stringify(request)));
}

export const planner = {
  /** Make a new week, with favorites more often and every pin in it. */
  generate: (settings: Settings, have: string[], seed: number, favorites: string[], recent: string[], pins: Pin[],
    prices: PriceFixes, ruledOut: string[]) =>
    call<Generated>(java.generate, { settings, have, seed, favorites, recent, pins, prices, ruledOut }),
  /** The full plan for a week of chosen recipes. */
  derive: (settings: Settings, choices: Choices, have: string[], prices: PriceFixes) =>
    call<Plan>(java.derive, { settings, choices, have, prices }),
  /** A few alternatives for one meal. */
  swaps: (settings: Settings, choices: Choices, have: string[], day: number, slot: Slot, seed: number, favorites: string[],
    prices: PriceFixes, ruledOut: string[]) =>
    call<SwapOption[]>(java.swaps, { settings, choices, have, day, slot, seed, favorites, prices, ruledOut }),
  /** Put a recipe in a slot. */
  swap: (choices: Choices, day: number, slot: Slot, recipeId: string) =>
    call<Choices>(java.swap, { choices, day, slot, recipeId }),
  /** Move a dinner to another day. */
  move: (settings: Settings, choices: Choices, from: number, to: number) =>
    call<{ choices: Choices; settings: Settings }>(java.move, { settings, choices, from, to }),
};
