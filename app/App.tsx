import React, { useEffect, useState } from 'react';
import { ActivityIndicator, Platform, Pressable, StyleSheet, Text, View } from 'react-native';
import { StatusBar } from 'expo-status-bar';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { useApp } from './src/state';
import { WeekSetup } from './src/screens/WeekSetup';
import { PlanScreen } from './src/screens/PlanScreen';
import { GroceryScreen } from './src/screens/GroceryScreen';
import { RecipeScreen } from './src/screens/RecipeScreen';
import { C } from './src/ui';

type Tab = 'plan' | 'groceries' | 'week';

function Main() {
  const app = useApp();
  const [tab, setTab] = useState<Tab>('week');
  const [recipe, setRecipe] = useState<{ id: string; servings: number; leftoverFrom?: number } | null>(null);

  // in a browser, the back button or swipe closes the recipe instead of leaving the app
  const recipeOpen = recipe !== null;
  useEffect(() => {
    if (Platform.OS !== 'web' || !recipeOpen) return;
    window.history.pushState({ recipe: true }, '');
    const close = () => setRecipe(null);
    window.addEventListener('popstate', close);
    return () => window.removeEventListener('popstate', close);
  }, [recipeOpen]);
  const closeRecipe = () => { if (Platform.OS === 'web') window.history.back(); else setRecipe(null); };

  useEffect(() => { if (app.loaded && app.saved.choices) setTab('plan'); }, [app.loaded]);

  if (!app.loaded) {
    return (
      <View style={[st.fill, { alignItems: 'center', justifyContent: 'center', padding: 24, gap: 14 }]}>
        <ActivityIndicator color={C.green} />
      </View>
    );
  }
  const tabs: [Tab, string][] = [['plan', 'Plan'], ['groceries', 'Groceries'], ['week', 'Week']];
  return (
    <View style={st.fill}>
      {recipe ? (
        <RecipeScreen app={app} id={recipe.id} servings={recipe.servings} leftoverFrom={recipe.leftoverFrom} subs={app.plan?.subs}
          onClose={closeRecipe} />
      ) : null}
      <View style={recipe ? st.hidden : st.fill}>
      {app.error ? (
        <Pressable onPress={app.clearError} style={st.error} accessibilityRole="button">
          <Text style={st.errorText}>{app.error} Tap to dismiss.</Text>
        </Pressable>
      ) : null}
      <View style={st.fill}>
        {tab === 'week' && <WeekSetup app={app} onDone={() => setTab('plan')} />}
        {/* these stay loaded while hidden, so you come back to the same spot in the list */}
        <View style={tab === 'plan' ? st.fill : st.hidden}>
          <PlanScreen app={app} openRecipe={(id, servings, leftoverFrom) => setRecipe({ id, servings, leftoverFrom })} goSetup={() => setTab('week')} />
        </View>
        <View style={tab === 'groceries' ? st.fill : st.hidden}><GroceryScreen app={app} /></View>
      </View>
      {app.saved.setupDone ? (
        <View style={st.tabs} accessibilityRole="tablist">
          {tabs.map(([k, label]) => (
            <Pressable key={k} onPress={() => setTab(k)} style={st.tab} accessibilityRole="tab" accessibilityState={{ selected: tab === k }}>
              <View style={[st.dot, tab === k && { backgroundColor: C.green }]} />
              <Text style={[st.tabText, tab === k && { color: C.green }]}>{label}</Text>
            </Pressable>
          ))}
        </View>
      ) : null}
      </View>
    </View>
  );
}

export default function App() {
  return (
    <SafeAreaProvider>
      <SafeAreaView style={[st.fill, { backgroundColor: C.bg }]} edges={['top', 'bottom']}>
        <StatusBar style="dark" />
        <View style={st.frame}><Main /></View>
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

const st = StyleSheet.create({
  fill: { flex: 1, backgroundColor: C.bg },
  hidden: { display: 'none' },
  frame: { flex: 1, width: '100%', maxWidth: 560, alignSelf: 'center' },
  tabs: { flexDirection: 'row', borderTopWidth: 1, borderColor: C.line, backgroundColor: '#FBF9F4', paddingTop: 8, paddingBottom: 6 },
  tab: { flex: 1, alignItems: 'center', gap: 4, paddingVertical: 4 },
  dot: { width: 6, height: 6, borderRadius: 3, backgroundColor: 'transparent' },
  error: { backgroundColor: '#F6E3DC', padding: 10 },
  errorText: { color: '#B4462B', fontSize: 13, fontWeight: '600' },
  tabText: { fontSize: 13, fontWeight: '600', color: C.sub },
});
