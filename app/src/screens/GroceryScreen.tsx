import React, { useState } from 'react';
import { Modal, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { App } from '../state';
import { capital, formatQty, itemName, kitchenAmount, mealIndex, pieceHint } from '../format';
import type { GroceryItem, Plan } from '../types';
import { blends, data, meta, pricesAreOld, pricesChecked } from '../data';
import { Button, C, Card, H1, H2, money, P, Small, Tick } from '../ui';
import { BudgetBar, prepList } from './PlanScreen';

function amount(g: GroceryItem) {
  const pack = g.packages > 1 ? `${g.packages} × ` : '';
  return `${pack}${money(g.price)}`;
}
const UNIT_PLURAL: Record<string, string> = { packet: 'packets', slice: 'slices', bunch: 'bunches', can: 'cans', head: 'heads' };
function unitText(n: number, unit: string) {
  if (unit === 'each') return '';
  return ' ' + (n > 1.01 && UNIT_PLURAL[unit] ? UNIT_PLURAL[unit] : unit);
}
const KITCHEN_PLURAL: Record<string, string> = { stick: 'sticks', cup: 'cups', slice: 'slices', packet: 'packets', bunch: 'bunches' };
function usage(g: GroceryItem) {
  const bought = g.packages * g.size;
  if (g.needed >= bought * 0.95) return g.packages > 1 ? 'Uses all of them' : 'Uses all of it';
  if (Math.abs(g.needed / bought - 0.5) < 0.03) return 'Uses half';
  const k = kitchenAmount(g.key, g.needed, g.unit, 'buy');
  const n = formatQty(k.qty);
  if (!n) return 'Uses a little';
  const u = k.unit === 'each' ? '' : ' ' + (k.qty > 1.01 && KITCHEN_PLURAL[k.unit] ? KITCHEN_PLURAL[k.unit] : k.unit);
  if (k.unit !== g.unit || bought === 1) return bought === 1 && k.unit === g.unit ? 'Uses part of it' : `Uses about ${n}${u}`; // e.g. tbsp of butter
  const hint = g.unit === 'lb' ? pieceHint(g.key, g.needed * 16) : '';
  return `Uses ${n} of ${formatQty(bought)}${unitText(bought, g.unit)}${hint}`;
}

const shortName = (key: string) => capital(itemName(key));
function packText(g: GroceryItem) {
  if (g.key === 'butter' && g.unit === 'oz') return `${formatQty(g.size / 4)} sticks`;
  const hint = g.unit === 'lb' ? pieceHint(g.key, g.size * 16).replace(/[()]/g, '').trim() : '';
  if (hint) return `${formatQty(g.size)} lb · ${hint}`;
  if (g.unit === 'each') return g.size === 1 ? '' : `pack of ${formatQty(g.size)}`;
  return `${formatQty(g.size)} ${UNIT_PLURAL[g.unit] && g.size > 1.01 ? UNIT_PLURAL[g.unit] : g.unit}`;
}

export function GroceryScreen({ app }: { app: App }) {
  const { plan, saved } = app;
  const [showBasics, setShowBasics] = useState(false);
  const [pricing, setPricing] = useState<GroceryItem | null>(null);
  if (!plan) return <View style={{ padding: 20 }}><H1>Groceries</H1><P>Make a plan first.</P></View>;

  const buy = plan.groceries.filter(g => !g.basic && !app.have.has(g.key));
  const haveIt = plan.groceries.filter(g => !g.basic && app.have.has(g.key));
  const basics = plan.groceries.filter(g => g.basic);
  const unpriced = notOnPriceList(plan);
  const homemade = prepList(plan).map(p => ({ name: p.name, needs: blendNeeds(p.id) }));
  const aisles = [...new Set(buy.map(g => g.aisle))];
  const checked = new Set(saved.checked);
  const left = buy.filter(g => !checked.has(g.key)).length;

  return (
    <ScrollView contentContainerStyle={{ padding: 20, gap: 14, paddingBottom: 40 }}>
      <View>
        <H1>Groceries</H1>
        <Small style={{ marginTop: 4 }}>{meta.store.name} · {left} of {buy.length} left to grab</Small>
      </View>
      <Card style={{ gap: 10 }}>
        <BudgetBar total={plan.total} budget={saved.settings.budget} />
        {pricesAreOld() ? <Small style={{ color: C.amber }}>Prices were last checked {pricesChecked}, so the total may be off. Tap a price to correct it.</Small> : null}
      </Card>

      {aisles.map(a => (
        <Card key={a} style={{ paddingVertical: 8 }}>
          <H2 style={{ fontSize: 15, color: C.sub, marginVertical: 6 }}>{a}</H2>
          {buy.filter(g => g.aisle === a).map(g => (
            <Item key={g.key} g={g} fixed={g.key in saved.priceFixes} onPrice={() => setPricing(g)} done={checked.has(g.key)} onCheck={() => app.toggleChecked(g.key)}
              action="Have it" onAction={() => app.toggleHave(g.key)} />
          ))}
        </Card>
      ))}

      {unpriced.length ? (
        <Card style={{ paddingVertical: 8 }}>
          <H2 style={{ fontSize: 15, color: C.sub, marginVertical: 6 }}>Also look for</H2>
          <Small style={{ marginBottom: 6 }}>We couldn’t find a price for these, so they’re not in the total.</Small>
          {unpriced.map(u => (
            <Pressable key={u.item} style={st.item} onPress={() => app.toggleChecked(`?${u.item}`)} accessibilityRole="checkbox"
              accessibilityState={{ checked: checked.has(`?${u.item}`) }} aria-checked={checked.has(`?${u.item}`)} accessibilityLabel={u.item}>
              <Tick on={checked.has(`?${u.item}`)} />
              <View style={{ flex: 1, opacity: checked.has(`?${u.item}`) ? 0.5 : 1 }}>
                <Text style={[st.name, checked.has(`?${u.item}`) && { textDecorationLine: 'line-through' }]}>{capital(u.item)}</Text>
                <Small>{u.meals.join(', ')}</Small>
              </View>
            </Pressable>
          ))}
        </Card>
      ) : null}

      {homemade.length ? (
        <Card style={{ paddingVertical: 8, gap: 8 }}>
          <H2 style={{ fontSize: 15, color: C.sub, marginTop: 6 }}>For homemade blends and sauces</H2>
          <Small>Check that you have these. They’re not in the total.</Small>
          {homemade.map(h => (
            <View key={h.name} style={{ borderTopWidth: 1, borderColor: '#F0EBE1', paddingTop: 8 }}>
              <Text style={st.name}>{h.name}</Text>
              <Small>{capital(h.needs)}</Small>
            </View>
          ))}
        </Card>
      ) : null}

      {haveIt.length ? (
        <Card style={{ paddingVertical: 8 }}>
          <H2 style={{ fontSize: 15, color: C.sub, marginVertical: 6 }}>Already have (not counted)</H2>
          {haveIt.map(g => (
            <Item key={g.key} g={g} fixed={g.key in saved.priceFixes} onPrice={() => setPricing(g)} muted action="Need it" onAction={() => app.toggleHave(g.key)} />
          ))}
        </Card>
      ) : null}

      <Card style={{ paddingVertical: 8 }}>
        <Pressable onPress={() => setShowBasics(v => !v)} accessibilityRole="button" style={{ paddingVertical: 6 }}>
          <H2 style={{ fontSize: 15, color: C.sub }}>Pantry basics ({basics.length}) {showBasics ? '▾' : '▸'}</H2>
          <Small>Spices, oils, flour, soy sauce and the like. Not counted unless you mark one as needed.</Small>
        </Pressable>
        {showBasics && basics.map(g => {
          const need = app.have.has('!' + g.key);
          return (
            <Item key={g.key} g={g} fixed={g.key in saved.priceFixes} onPrice={() => setPricing(g)} muted={!need} action={need ? 'Have it' : 'Need it'}
              onAction={() => app.toggleHave('!' + g.key)} />
          );
        })}
      </Card>
      <Small style={{ textAlign: 'center' }}>
        Prices are estimates from the store’s website and can change. Tap one to correct it; yours is kept for future plans.
      </Small>
      {pricing ? (
        <PriceEditor g={pricing} fixed={pricing.key in saved.priceFixes} onClose={() => setPricing(null)}
          onSave={price => { app.fixPrice(pricing.key, price); setPricing(null); }} />
      ) : null}
    </ScrollView>
  );
}

/** Ingredients this week's meals need that aren't on our price list, like lime leaves. */
function notOnPriceList(plan: Plan) {
  const out = new Map<string, string[]>();
  for (const c of plan.cooked) {
    const m = mealIndex(data)[c.recipeId];
    for (const i of [...m.ingredients, ...m.pantry]) {
      if (i.key || /optional/i.test(i.item)) continue;
      const meals = out.get(i.item) ?? [];
      out.set(i.item, meals.includes(m.name) ? meals : [...meals, m.name]);
    }
  }
  return [...out].map(([item, meals]) => ({ item, meals }));
}

/** What goes into a blend or sauce: "garlic powder, ground cumin, chili powder". */
function blendNeeds(id: string) {
  const b = blends[id];
  return [...(b.perPacket ?? []), ...(b.batch ?? [])].map(x => (typeof x === 'string' ? x : x.item)).join(', ');
}

/** Asks what a package really costs. Sits near the top so the phone's keyboard doesn't cover it. */
function PriceEditor({ g, fixed, onSave, onClose }: {
  g: GroceryItem; fixed: boolean; onSave: (price: number | null) => void; onClose: () => void;
}) {
  const [text, setText] = useState(g.price.toFixed(2));
  const price = Math.round(parseFloat(text) * 100) / 100;
  const ok = price > 0;
  return (
    <Modal visible transparent animationType="fade" onRequestClose={onClose}>
      <View style={st.dialogWrap}>
        <Pressable style={StyleSheet.absoluteFill} onPress={onClose} accessibilityLabel="Close without saving" />
        <Card style={{ gap: 12 }}>
          <H2>{shortName(g.key)}</H2>
          <Small>What does one cost? {packText(g) ? `Use the price for ${packText(g)}, not per pound or ounce.` : ''}</Small>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
            <Text style={st.dollar}>$</Text>
            <TextInput value={text} onChangeText={t => setText(t.replace(/[^0-9.]/g, ''))} keyboardType="decimal-pad" autoFocus
              selectTextOnFocus onSubmitEditing={() => { if (ok) onSave(price); }} accessibilityLabel={`Price of ${shortName(g.key)} in dollars`}
              style={st.priceInput} />
          </View>
          <View style={{ flexDirection: 'row', gap: 10 }}>
            <Button label="Save" disabled={!ok} style={{ flex: 1 }} onPress={() => onSave(price)} />
            <Button label="Cancel" kind="ghost" style={{ flex: 1 }} onPress={onClose} />
          </View>
          {fixed ? (
            <Button label={`Go back to ${money(data.prices[g.key].price)}`} kind="secondary" small onPress={() => onSave(null)} />
          ) : null}
        </Card>
      </View>
    </Modal>
  );
}

function Item({ g, fixed, onPrice, done, onCheck, muted, action, onAction }: {
  g: GroceryItem; fixed: boolean; onPrice: () => void; done?: boolean; onCheck?: () => void; muted?: boolean; action: string; onAction: () => void;
}) {
  return (
    <View style={st.item}>
      <Pressable style={st.itemMain} onPress={onCheck} disabled={!onCheck} accessibilityRole={onCheck ? 'checkbox' : undefined}
        accessibilityState={{ checked: !!done }} aria-checked={onCheck ? !!done : undefined} accessibilityLabel={g.name}>
        {onCheck ? <Tick on={!!done} /> : <View style={{ width: 24 }} />}
        <View style={{ flex: 1, opacity: done || muted ? 0.5 : 1 }}>
          <Text style={[st.name, done && { textDecorationLine: 'line-through' }]}>
            {shortName(g.key)}{packText(g) ? <Text style={st.pack}>{`  ${packText(g)}`}</Text> : null}
          </Text>
          <Text style={st.product} numberOfLines={1}>{g.name}</Text>
          <Small>{usage(g)} · {g.usedBy.length > 2 ? `${g.usedBy.length} meals` : g.usedBy.join(', ')}</Small>
        </View>
      </Pressable>
      <View style={{ alignItems: 'flex-end', gap: 2 }}>
        <Pressable onPress={onPrice} hitSlop={{ top: 8, left: 10, right: 10 }} accessibilityRole="button"
          accessibilityLabel={`${shortName(g.key)} costs ${amount(g)}${fixed ? ', your price' : ''}. Correct it`} style={{ alignItems: 'flex-end' }}>
          <Text style={[st.price, (done || muted) && { color: C.faint }]}>{amount(g)}</Text>
          {fixed ? <Text style={st.yours}>your price</Text> : null}
        </Pressable>
        <Pressable onPress={onAction} hitSlop={{ bottom: 8, left: 10, right: 10 }} style={{ paddingVertical: 6 }} accessibilityRole="button" accessibilityLabel={`${action}: ${g.name}`}>
          <Text style={{ color: C.green, fontSize: 13, fontWeight: '600' }}>{action}</Text>
        </Pressable>
      </View>
    </View>
  );
}

const st = StyleSheet.create({
  item: { flexDirection: 'row', alignItems: 'center', gap: 12, paddingVertical: 10, borderTopWidth: 1, borderColor: '#F0EBE1' },
  itemMain: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 12 },
  name: { fontSize: 15, color: C.ink, fontWeight: '500' },
  pack: { fontSize: 13, color: C.sub, fontWeight: '400' },
  product: { fontSize: 12, color: C.faint, marginBottom: 1 },
  price: { fontSize: 15, fontWeight: '600', color: C.ink, textDecorationLine: 'underline', textDecorationStyle: 'dotted', textDecorationColor: C.faint },
  yours: { fontSize: 11, color: C.sub },
  dialogWrap: { flex: 1, backgroundColor: 'rgba(0,0,0,0.3)', padding: 24, paddingTop: 90 },
  dollar: { fontSize: 28, fontWeight: '600', color: C.ink },
  priceInput: { flex: 1, minWidth: 0, fontSize: 28, fontWeight: '600', color: C.ink, borderBottomWidth: 2, borderColor: C.green, paddingVertical: 2 },
});
