import React from 'react';
import { Redirect, router } from 'expo-router';
import { useSharedApp } from '../../app-context';
import { PlanScreen } from '../../screens/PlanScreen';

export default function PlanRoute() {
  const app = useSharedApp();
  // nothing to show before the first plan, so start with setting up the week
  if (!app.saved.setupDone && !app.busy) return <Redirect href="/week" />;
  return (
    <PlanScreen
      app={app}
      goSetup={() => router.navigate('/week')}
      openRecipe={(id, servings, leftoverFrom) => router.push({
        pathname: '/recipe/[id]',
        params: { id, servings, ...(leftoverFrom === undefined ? {} : { from: leftoverFrom }) },
      })}
    />
  );
}
