import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App';
import { useSettingsStore } from './stores/settingsStore';
import { applyTheme } from './utils/theme';
import './styles.css';

// Apply the saved theme before the first paint to avoid a flash.
applyTheme(useSettingsStore.getState().theme);

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);