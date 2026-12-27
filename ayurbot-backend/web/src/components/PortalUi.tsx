import React from 'react';

export function StatusPill({ status, label }: { status: string; label?: string }) {
  const key = status.toLowerCase();
  const cls =
    key === 'approved' || key === 'accepted' || key === 'completed' || key === 'transfer_due' || key === 'screened'
      ? 'pill pill-pos'
      : key === 'rejected' || key === 'suspended' || key === 'declined' || key === 'recovery_due' || key === 'flagged' || key === 'cancelled'
        ? 'pill pill-neg'
        : key === 'on_hold' || key === 'pending' || key === 'pending_approval' || key === 'processing'
          ? 'pill pill-hold'
          : 'pill pill-neutral';

  return <span className={cls}>{label ?? status.replace(/_/g, ' ').toUpperCase()}</span>;
}

export function KpiCard({
  label,
  value,
  hint,
  tone = 'neutral',
}: {
  label: string;
  value: string | number;
  hint?: string;
  tone?: 'pos' | 'neg' | 'hold' | 'neutral';
}) {
  return (
    <div className="card" style={{ padding: 16 }}>
      <div className="kpi-label">{label}</div>
      <div
        className="kpi-value"
        style={{
          color:
            tone === 'neg'
              ? 'var(--ay-danger)'
              : tone === 'pos'
                ? 'var(--ay-emerald)'
                : tone === 'hold'
                  ? 'var(--ay-gold)'
                  : 'var(--ay-obsidian)',
        }}
      >
        {value}
      </div>
      {hint && <div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{hint}</div>}
    </div>
  );
}

export function ErrorBanner({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="alert alert-error" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12, flexWrap: 'wrap' }}>
      <span>{message}</span>
      {onRetry && (
        <button type="button" className="btn btn-outline btn-sm" onClick={onRetry}>
          Retry
        </button>
      )}
    </div>
  );
}

export function EmptyPanel({ title, subtitle, action }: { title: string; subtitle: string; action?: React.ReactNode }) {
  return (
    <div className="card" style={{ textAlign: 'center', padding: '36px 20px', display: 'grid', gap: 8, justifyItems: 'center' }}>
      <strong style={{ fontSize: 16 }}>{title}</strong>
      <p style={{ margin: 0, maxWidth: 460, fontSize: 13, color: 'var(--ay-muted)' }}>{subtitle}</p>
      {action}
    </div>
  );
}

export function Modal({
  title,
  subtitle,
  onClose,
  children,
}: {
  title: string;
  subtitle?: string;
  onClose: () => void;
  children: React.ReactNode;
}) {
  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div>
            <h2 style={{ margin: 0, fontSize: 18 }}>{title}</h2>
            {subtitle && <p style={{ margin: '4px 0 0', fontSize: 13, color: 'var(--ay-muted)' }}>{subtitle}</p>}
          </div>
          <button type="button" className="btn btn-outline btn-sm" onClick={onClose} aria-label="Close modal">
            Close
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}
