import React from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Link, Navigate, Route, Routes } from 'react-router-dom';
import './theme.css';
import { SellerPortalPage } from './features/seller/SellerPortalPage';
import { AdminBalancesPage } from './features/admin/AdminBalancesPage';

function App() {
  return (
    <BrowserRouter>
      <header
        style={{
          background: 'var(--ay-obsidian)',
          color: '#FBF3E7',
          padding: '14px 24px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
        }}
      >
        <strong style={{ letterSpacing: '0.04em' }}>AYURBOT.IN PORTALS</strong>
        <nav style={{ display: 'flex', gap: 16 }}>
          <Link to="/seller" style={{ color: '#FBF3E7', textDecoration: 'none' }}>
            Seller Portal (/seller)
          </Link>
          <Link to="/admin" style={{ color: '#E2B474', textDecoration: 'none' }}>
            Admin Dashboard (/admin)
          </Link>
        </nav>
      </header>
      <main style={{ maxWidth: 1120, margin: '24px auto', padding: '0 20px' }}>
        <Routes>
          <Route path="/seller/*" element={<SellerPortalPage />} />
          <Route path="/admin/*" element={<AdminBalancesPage />} />
          <Route path="*" element={<Navigate to="/seller" replace />} />
        </Routes>
      </main>
    </BrowserRouter>
  );
}

createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);
