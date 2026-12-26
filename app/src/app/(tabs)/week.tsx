import React from 'react';
import { router } from 'expo-router';
import { useSharedApp } from '../../app-context';
import { WeekSetup } from '../../screens/WeekSetup';

export default function WeekRoute() {
  return <WeekSetup app={useSharedApp()} onDone={() => router.navigate('/')} />;
}
