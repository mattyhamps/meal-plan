// Recipes, prices, blends and store info, bundled with the app.
import blendList from '../planner/generated/blends.json';
import info from '../planner/generated/meta.json';
import meals from '../planner/generated/meals.json';
import prices from '../planner/generated/prices.json';
import { isBasicKey } from '../planner';
import type { Data, Meal, Price } from '../types';

export type Blend = {
  id: string; name: string; kind: string; packetSize?: string;
  perPacket?: (string | { item: string; qty: number; unit: string })[];
  jarRatioParts?: Record<string, number>;
  batch?: string[]; method?: string; buy?: string; source?: string;
};

export const data: Data = {
  meals: meals as Meal[],
  prices: Object.fromEntries(Object.entries(prices).map(([key, p]): [string, Price] => [key, { ...p, basic: isBasicKey(key) }])),
};
export const blends: Record<string, Blend> = Object.fromEntries((blendList as Blend[]).map(b => [b.id, b]));
export const meta: { store: { name?: string; address?: string }; asOf: string } = info;

/** Store prices drift, so after this many days the app says the totals may be off. */
const PRICES_GOOD_FOR_DAYS = 45;
const checked = new Date(`${meta.asOf}T12:00:00`); // noon, so the date is the same in every US time zone
/** When the prices were checked, like "November 19". */
export const pricesChecked = checked.toLocaleDateString('en-US', { month: 'long', day: 'numeric' });
export const pricesAreOld = () => Date.now() - checked.getTime() > PRICES_GOOD_FOR_DAYS * 24 * 60 * 60 * 1000;

// Starting budgets for each household size, when you're buying everything except pantry basics. Set where weeks start
// to have real variety: about $25 less is possible for two people, but it's the same few dinners every time.
export const suggestedBudget: Record<number, number> = { 1: 95, 2: 125, 3: 145, 4: 180 };
