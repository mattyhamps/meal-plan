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

// Starting budgets, set a bit above the cheapest week the planner can find for each household size
// when you're buying everything except pantry basics.
export const suggestedBudget: Record<number, number> = { 1: 90, 2: 115, 3: 140, 4: 175 };
