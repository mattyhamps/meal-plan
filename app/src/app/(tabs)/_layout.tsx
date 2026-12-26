import React from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { router } from 'expo-router';
import { Tabs } from 'expo-router/js-tabs';
import { useSharedApp } from '../../app-context';
import { C } from '../../ui';

const TABS = [
  { name: 'index', label: 'Plan', href: '/' },
  { name: 'groceries', label: 'Groceries', href: '/groceries' },
  { name: 'week', label: 'Week', href: '/week' },
] as const;

export default function TabsLayout() {
  const app = useSharedApp();
  return (
    <View style={{ flex: 1 }}>
      {app.error ? (
        <Pressable onPress={app.clearError} style={st.error} accessibilityRole="button">
          <Text style={st.errorText}>{app.error} Tap to dismiss.</Text>
        </Pressable>
      ) : null}
      <Tabs
        screenOptions={{ headerShown: false, title: 'Meal Plan', sceneStyle: { backgroundColor: C.bg } }}
        tabBar={({ state }) => (app.saved.setupDone ? (
          <View style={st.tabs} accessibilityRole="tablist">
            {TABS.map(t => {
              const on = state.routes[state.index].name === t.name;
              return (
                <Pressable key={t.name} onPress={() => router.navigate(t.href)} style={st.tab} accessibilityRole="tab"
                  accessibilityState={{ selected: on }} aria-selected={on}>
                  <View style={[st.dot, on && { backgroundColor: C.green }]} />
                  <Text style={[st.tabText, on && { color: C.green }]}>{t.label}</Text>
                </Pressable>
              );
            })}
          </View>
        ) : null)}
      >
        {TABS.map(t => <Tabs.Screen key={t.name} name={t.name} />)}
      </Tabs>
    </View>
  );
}

const st = StyleSheet.create({
  tabs: { flexDirection: 'row', borderTopWidth: 1, borderColor: C.line, backgroundColor: '#FBF9F4', paddingTop: 8, paddingBottom: 6 },
  tab: { flex: 1, alignItems: 'center', gap: 4, paddingVertical: 4 },
  dot: { width: 6, height: 6, borderRadius: 3, backgroundColor: 'transparent' },
  tabText: { fontSize: 13, fontWeight: '600', color: C.sub },
  error: { backgroundColor: C.redSoft, padding: 10 },
  errorText: { color: C.red, fontSize: 13, fontWeight: '600' },
});
