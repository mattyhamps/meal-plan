import React, { createContext, useContext } from 'react';
import { App, useApp } from './state';

const Context = createContext<App | null>(null);

/** Holds the week, settings and favorites, so every screen shares them. */
export function AppProvider({ children }: { children: React.ReactNode }) {
  return <Context.Provider value={useApp()}>{children}</Context.Provider>;
}

export function useSharedApp(): App {
  const app = useContext(Context);
  if (!app) throw new Error('useSharedApp needs an AppProvider above it');
  return app;
}
