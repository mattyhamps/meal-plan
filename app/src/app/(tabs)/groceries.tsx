import React from 'react';
import { useSharedApp } from '../../app-context';
import { GroceryScreen } from '../../screens/GroceryScreen';

export default function GroceriesRoute() {
  return <GroceryScreen app={useSharedApp()} />;
}
