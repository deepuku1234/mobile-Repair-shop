import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App.jsx';
import { startResponsiveTables } from './responsiveTables.js';
import { startFormValidation } from './formValidation.js';
// Inter font, bundled with the app (no request to Google Fonts). Only the character sets a page
// actually uses are downloaded.
import '@fontsource-variable/inter';
import './styles.css';

const root = document.getElementById('root');
startResponsiveTables(root);
startFormValidation();

createRoot(root).render(
  <StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </StrictMode>,
);
