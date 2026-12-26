import React from 'react';
import { Redirect, router, useLocalSearchParams } from 'expo-router';
import { useSharedApp } from '../../app-context';
import { data } from '../../data';
import { mealIndex } from '../../format';
import { RecipeScreen } from '../../screens/RecipeScreen';
import { DAYS } from '../../types';

/** GitHub Pages only serves files, so make a page for every recipe when the site is built. */
export function generateStaticParams() {
  return data.meals.map(m => ({ id: m.id }));
}

export default function RecipeRoute() {
  const app = useSharedApp();
  // servings: how many to show amounts for. from: the day this was cooked, when it's leftovers.
  const { id, servings, from } = useLocalSearchParams<{ id: string; servings?: string; from?: string }>();
  if (!mealIndex(data)[id]) return <Redirect href="/" />;
  const day = Number(from);
  return (
    <RecipeScreen
      app={app} id={id} servings={Number(servings) > 0 ? Number(servings) : app.saved.settings.people}
      leftoverFrom={from && DAYS[day] ? day : undefined} subs={app.plan?.subs}
      onClose={() => (router.canGoBack() ? router.back() : router.replace('/'))}
    />
  );
}
