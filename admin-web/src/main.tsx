import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { AuthProvider } from './auth/AuthProvider';
import { ToastProvider } from './components/Toast';
import { App } from './App';
import './styles/design-tokens.css';
import './styles/global.css';
import './styles/components.css';
import './styles/console-extras.css';
import './styles/toast.css';
import './styles/filter-panel.css';
import './styles/dark-mode.css';

const isDev = import.meta.env.DEV;

const root = createRoot(document.getElementById('root')!);

const AppWithProviders = () => (
  <BrowserRouter>
    <AuthProvider>
      <ToastProvider>
        <App />
      </ToastProvider>
    </AuthProvider>
  </BrowserRouter>
);

if (isDev) {
  root.render(<StrictMode><AppWithProviders /></StrictMode>);
} else {
  root.render(<AppWithProviders />);
}

export {};