import React from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, NavLink, Navigate, Route, Routes } from 'react-router-dom';
import './theme.css';
import { AuthProvider, useAuth } from './lib/auth';
import { SellerPortalPage } from './features/seller/SellerPortalPage';
import { AdminPortalPage } from './features/admin/AdminPortalPage';

function PortalShell() {
  const { user, logout } = useAuth();

  return (
    <div className="ay-shell">
      <header className="ay-topbar">
        <NavLink to={user && user.role !== 'seller' ? '/admin' : '/seller'} className="ay-brand">
          <span className="ay-brand-dot" aria-hidden="true">A</span>
          <span>AYURBOT.IN PORTALS</span>
        </NavLink>
        <nav className="ay-nav" aria-label="Portal switcher">
          <NavLink to="/seller" className={({ isActive }) => `ay-nav-link ${isActive ? 'active' : ''}`}>
            Seller Portal
          </NavLink>
          <NavLink to="/admin" className={({ isActive }) => `ay-nav-link ${isActive ? 'active' : ''}`}>
            Admin Dashboard
          </NavLink>
          {user && (
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => void logout()}>
              Sign Out
            </button>
          )}
        </nav>
      </header>
      <main className="ay-main">
        <Routes>
          <Route path="/seller/*" element={<SellerPortalPage />} />
          <Route path="/admin/*" element={<AdminPortalPage />} />
          <Route path="*" element={<Navigate to="/seller" replace />} />
        </Routes>
      </main>
    </div>
  );
}

createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <PortalShell />
      </AuthProvider>
    </BrowserRouter>
  </React.StrictMode>
);
