console.log("=== 1. main.tsx starting ===");

import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { LocalizationProvider } from '@mui/x-date-pickers';
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs';
import App from './App';
import './index.css';

console.log("=== 2. Imports loaded ===");

const rootElement = document.getElementById("root");
console.log("=== 3. Root element:", rootElement);

if (rootElement) {
  ReactDOM.createRoot(rootElement).render(
    <React.StrictMode>
      <LocalizationProvider dateAdapter={AdapterDayjs}>
        <BrowserRouter>
          <App />
        </BrowserRouter>
      </LocalizationProvider>
    </React.StrictMode>
  );
  console.log("=== 4. React render called ===");
} else {
  console.error("=== ERROR: Root element not found ===");
}