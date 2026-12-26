import React from 'react';
import { ActivityIndicator, StyleSheet, View } from 'react-native';
import Head from 'expo-router/head';
import { Stack } from 'expo-router/stack';
import { StatusBar } from 'expo-status-bar';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { AppProvider, useSharedApp } from '../app-context';
import { C } from '../ui';

// opening a recipe's address directly still puts the plan behind it, so there's something to go back to
export const unstable_settings = { initialRouteName: '(tabs)' };

function Screens() {
  const app = useSharedApp();
  // wait for the saved week, so screens never flash an empty one
  if (!app.loaded) return <View style={st.loading}><ActivityIndicator color={C.green} /></View>;
  return <Stack screenOptions={{ headerShown: false, title: 'Meal Plan', contentStyle: { backgroundColor: C.bg } }} />;
}

export default function RootLayout() {
  return (
    <SafeAreaProvider>
      <Head>
        <title>Meal Plan</title>
        <meta name="theme-color" content={C.bg} />
      </Head>
      <AppProvider>
        <SafeAreaView style={st.fill} edges={['top', 'bottom']}>
          <StatusBar style="dark" />
          <View style={st.frame}><Screens /></View>
        </SafeAreaView>
      </AppProvider>
    </SafeAreaProvider>
  );
}

const st = StyleSheet.create({
  fill: { flex: 1, backgroundColor: C.bg },
  frame: { flex: 1, width: '100%', maxWidth: 560, alignSelf: 'center' },
  loading: { flex: 1, alignItems: 'center', justifyContent: 'center' },
});
