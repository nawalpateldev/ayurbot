import React, { useState } from 'react';
import { useAuth } from '../lib/auth';
import { ErrorBanner } from './PortalUi';

export function PortalLoginCard({
  portalLabel,
  description,
  allowedHint,
}: {
  portalLabel: string;
  description: string;
  allowedHint: string;
}) {
  const { login } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!email.trim() || !password) {
      setError('Enter both your email address and password.');
      return;
    }
    setSubmitting(true);
    try {
      await login(email.trim(), password);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to sign in right now.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ maxWidth: 440, margin: '48px auto' }}>
      <div className="card" style={{ display: 'grid', gap: 16 }}>
        <div>
          <span className="pill pill-hold" style={{ marginBottom: 10 }}>{portalLabel}</span>
          <h1 style={{ margin: '6px 0 4px', fontSize: 22 }}>Sign in to Ayurbot</h1>
          <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>{description}</p>
        </div>

        {error && <ErrorBanner message={error} />}

        <form onSubmit={handleSubmit} className="form-grid">
          <div className="field">
            <label htmlFor="portal-email">Email Address</label>
            <input
              id="portal-email"
              type="email"
              autoComplete="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="name@ayurbot.in"
            />
          </div>
          <div className="field">
            <label htmlFor="portal-password">Password</label>
            <input
              id="portal-password"
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter your password"
            />
          </div>
          <button type="submit" className="btn btn-primary" disabled={submitting} style={{ marginTop: 4 }}>
            {submitting ? 'Signing in...' : 'Sign In'}
          </button>
        </form>

        <p style={{ margin: 0, fontSize: 12, color: 'var(--ay-muted)' }}>
          {allowedHint} Session tokens are held strictly in browser memory and cleared on refresh or sign out.
        </p>
      </div>
    </div>
  );
}
