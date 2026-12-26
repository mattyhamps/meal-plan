import React, { useState } from 'react';
import { FlatList, Modal, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { App } from './state';
import { data } from './data';
import { timeText, totalMinutes } from './format';
import { isPlannable } from './planner';
import { DAYS, MealType, Pin } from './types';
import { Button, C, Chip, H2, Small } from './ui';

/** Heart that marks a recipe as a favorite. */
export function Heart({ app, id, name }: { app: App; id: string; name: string }) {
  const on = app.favorites.has(id);
  return (
    <Pressable onPress={() => app.toggleFavorite(id)} style={st.heart} accessibilityRole="checkbox"
      accessibilityState={{ checked: on }} aria-checked={on} accessibilityLabel={`Favorite ${name}`}>
      <Text style={[st.heartText, on && { color: C.red }]}>{on ? '♥\uFE0E' : '♡\uFE0E'}</Text>
    </Pressable>
  );
}

/** Which day a pinned meal goes on. Only dinners have a choice: breakfasts and lunches repeat all week. */
export function PinDay({ app, pin, type }: { app: App; pin: Pin; type: MealType }) {
  if (type !== 'Dinner') return <Small>Every {type.toLowerCase()} in your next plan.</Small>;
  return (
    <View style={st.days}>
      {[null, 0, 1, 2, 3, 4, 5, 6].map(d => (
        <Chip key={d ?? 'any'} label={d === null ? 'Any day' : DAYS[d]} on={pin.day === d}
          onPress={() => app.setPin(pin.recipeId, d)} style={{ paddingHorizontal: 11 }} />
      ))}
    </View>
  );
}

const TYPES: MealType[] = ['Dinner', 'Lunch', 'Breakfast'];

/** Every recipe the planner can use, to favorite or to pin into the next plan. */
export function MealPicker({ app, onClose }: { app: App; onClose: () => void }) {
  const [type, setType] = useState<MealType>('Dinner');
  const [search, setSearch] = useState('');
  // favorites come first, as they were when the list opened, so rows don't jump when a heart is tapped
  const [first] = useState(app.favorites);
  const words = search.trim().toLowerCase();
  const list = data.meals
    .filter(m => m.type === type && isPlannable(m.id) && m.name.toLowerCase().includes(words))
    .sort((a, b) => Number(first.has(b.id)) - Number(first.has(a.id)) || a.name.localeCompare(b.name));
  const ruledOut = new Set(app.saved.ruledOut);
  const pinned = new Set(app.saved.pins.map(p => p.recipeId));

  return (
    <Modal visible transparent animationType="slide" onRequestClose={onClose}>
      <Pressable style={st.backdrop} onPress={onClose} accessibilityLabel="Close meal list" />
      <View style={st.sheet}>
        <View style={{ flexDirection: 'row', alignItems: 'center' }}>
          <H2 style={{ flex: 1 }}>Pick a meal</H2>
          <Button label="Done" small onPress={onClose} />
        </View>
        <View style={{ flexDirection: 'row', gap: 8 }}>
          {TYPES.map(t => <Chip key={t} label={t} on={type === t} onPress={() => setType(t)} style={{ flex: 1, paddingHorizontal: 6 }} />)}
        </View>
        <TextInput value={search} onChangeText={setSearch} placeholder="Search" placeholderTextColor={C.faint}
          accessibilityLabel="Search meals" autoCorrect={false} style={st.search} />
        <FlatList
          data={list} keyExtractor={m => m.id} keyboardShouldPersistTaps="handled" style={{ flex: 1 }}
          ListEmptyComponent={<Small>No {type.toLowerCase()} matches “{search.trim()}”.</Small>}
          renderItem={({ item: m }) => {
            const on = pinned.has(m.id), mins = totalMinutes(m);
            if (ruledOut.has(m.id)) {
              return (
                <View style={st.row}>
                  <View style={{ flex: 1, paddingLeft: 52 }}>
                    <Text style={[st.name, { color: C.sub, textDecorationLine: 'line-through' }]}>{m.name}</Text>
                    <Small>Won’t be planned</Small>
                  </View>
                  <Button label="Allow it" small kind="ghost" onPress={() => app.allow(m.id)} />
                </View>
              );
            }
            return (
              <View style={st.row}>
                <Heart app={app} id={m.id} name={m.name} />
                <View style={{ flex: 1 }}>
                  <Text style={st.name}>{m.name}</Text>
                  {mins ? <Small>{timeText(mins)}</Small> : null}
                </View>
                <Button label={on ? 'Pinned ✓' : 'Pin'} small kind={on ? 'primary' : 'secondary'}
                  onPress={() => (on ? app.unpin(m.id) : app.setPin(m.id, null))} />
                <Pressable onPress={() => app.ruleOut(m.id)} style={st.no} accessibilityRole="button" accessibilityLabel={`Don’t plan ${m.name}`}>
                  <Text style={{ color: C.sub, fontSize: 16, fontWeight: '600' }}>✕</Text>
                </Pressable>
              </View>
            );
          }}
        />
      </View>
    </Modal>
  );
}

const st = StyleSheet.create({
  heart: { width: 44, height: 44, alignItems: 'center', justifyContent: 'center' },
  no: { width: 36, height: 44, alignItems: 'center', justifyContent: 'center' },
  heartText: { fontSize: 24, lineHeight: 28, color: C.sub },
  days: { flexDirection: 'row', flexWrap: 'wrap', gap: 6 },
  backdrop: { height: '12%', backgroundColor: 'rgba(0,0,0,0.3)' },
  sheet: { flex: 1, backgroundColor: C.bg, padding: 20, paddingBottom: 0, gap: 12 },
  // 16 px or more, or Safari zooms in when it's tapped
  search: { fontSize: 16, color: C.ink, backgroundColor: C.card, borderWidth: 1, borderColor: C.line, borderRadius: 10, paddingVertical: 10, paddingHorizontal: 14 },
  row: { flexDirection: 'row', alignItems: 'center', gap: 8, paddingVertical: 8, borderTopWidth: 1, borderColor: C.line },
  name: { fontSize: 16, color: C.ink, fontWeight: '500' },
});
