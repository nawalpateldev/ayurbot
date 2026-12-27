import React, { useState } from 'react';
import { ErrorBanner, Modal, StatusPill } from '../../components/PortalUi';
import { formatDateTime, formatInr, generateIdempotencyKey } from '../../lib/api';
import type { AdminBalanceRow, LedgerEntryRow } from '../../lib/types';

export function ModerationNoteModal({
  title,
  subtitle,
  requireNote,
  confirmLabel,
  confirmTone = 'danger',
  onClose,
  onConfirm,
}: {
  title: string;
  subtitle: string;
  requireNote: boolean;
  confirmLabel: string;
  confirmTone?: 'danger' | 'emerald' | 'primary';
  onClose: () => void;
  onConfirm: (note: string) => Promise<void>;
}) {
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (requireNote && note.trim().length < 3) {
      setError('Provide a written reason (minimum 3 characters).');
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onConfirm(note.trim());
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Action failed.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title={title} subtitle={subtitle} onClose={onClose}>
      <form onSubmit={submit} className="form-grid">
        {error && <ErrorBanner message={error} />}
        <div className="field">
          <label>{requireNote ? 'Moderation Reason *' : 'Note (Optional)'}</label>
          <textarea
            rows={3}
            maxLength={400}
            required={requireNote}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Recorded in the immutable audit log and shown to the seller."
          />
        </div>
        <div className="modal-actions">
          <button type="button" className="btn btn-outline" onClick={onClose}>Cancel</button>
          <button type="submit" className={`btn btn-${confirmTone}`} disabled={busy}>
            {busy ? 'Saving...' : confirmLabel}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export function CredentialSubmitModal({
  sellerName,
  onClose,
  onSubmit,
}: {
  sellerName: string;
  onClose: () => void;
  onSubmit: (payload: { credential_type: string; credential_reference: string }) => Promise<void>;
}) {
  const [type, setType] = useState('NCISM / State Ayurveda Council Registration');
  const [reference, setReference] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (reference.trim().length < 3) {
      setError('Enter the private registry or certificate reference.');
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onSubmit({ credential_type: type.trim(), credential_reference: reference.trim() });
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to submit credential.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal
      title="Submit Credential Evidence"
      subtitle={`${sellerName} — Reference is encrypted at rest and hidden from responses. A different admin must approve.`}
      onClose={onClose}
    >
      <form onSubmit={submit} className="form-grid">
        {error && <ErrorBanner message={error} />}
        <div className="field">
          <label>Credential Type *</label>
          <input required minLength={2} maxLength={120} value={type} onChange={(e) => setType(e.target.value)} />
        </div>
        <div className="field">
          <label>Private Registry / Reference *</label>
          <input required minLength={3} maxLength={500} value={reference} onChange={(e) => setReference(e.target.value)} placeholder="Stored encrypted on the server" />
        </div>
        <div className="modal-actions">
          <button type="button" className="btn btn-outline" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? 'Submitting...' : 'Submit as Pending'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export function PayoutModal({
  seller,
  onClose,
  onSubmit,
}: {
  seller: AdminBalanceRow;
  onClose: () => void;
  onSubmit: (payload: {
    amount_paise: number;
    method: 'neft' | 'imps' | 'upi' | 'bank_transfer';
    utr_reference: string;
    reason_note: string;
    idempotency_key: string;
  }) => Promise<void>;
}) {
  const [amountRupees, setAmountRupees] = useState((Math.max(0, seller.balance_paise) / 100).toFixed(2));
  const [method, setMethod] = useState<'neft' | 'imps' | 'upi' | 'bank_transfer'>('neft');
  const [utr, setUtr] = useState('');
  const [reason, setReason] = useState('');
  const [idemKey] = useState(() => generateIdempotencyKey(`payout_${seller.id}`));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    const amountPaise = Math.round(Number(amountRupees) * 100);
    if (!Number.isFinite(amountPaise) || amountPaise < 100) {
      setError('Enter an amount of at least ₹1.00.');
      return;
    }
    if (amountPaise > seller.balance_paise) {
      setError('Amount cannot exceed the seller’s positive balance.');
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onSubmit({
        amount_paise: amountPaise,
        method,
        utr_reference: utr.trim(),
        reason_note: reason.trim(),
        idempotency_key: idemKey,
      });
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to record payout.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal
      title="Record UTR Payout"
      subtitle={`${seller.name} · Available balance: ${formatInr(seller.balance_paise)}`}
      onClose={onClose}
    >
      <form onSubmit={submit} className="form-grid">
        {error && <ErrorBanner message={error} />}
        <div className="form-row">
          <div className="field">
            <label>Amount (INR) *</label>
            <input required type="number" step="0.01" min="1" value={amountRupees} onChange={(e) => setAmountRupees(e.target.value)} />
          </div>
          <div className="field">
            <label>Transfer Method *</label>
            <select value={method} onChange={(e) => setMethod(e.target.value as 'neft' | 'imps' | 'upi' | 'bank_transfer')}>
              <option value="neft">NEFT</option>
              <option value="imps">IMPS</option>
              <option value="upi">UPI</option>
              <option value="bank_transfer">Bank Transfer</option>
            </select>
          </div>
        </div>
        <div className="field">
          <label>UTR Reference *</label>
          <input required minLength={4} maxLength={80} value={utr} onChange={(e) => setUtr(e.target.value)} className="mono" placeholder="Bank / UPI transaction reference" />
        </div>
        <div className="field">
          <label>Reason / Batch Note *</label>
          <input required minLength={3} maxLength={300} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="e.g. Settlement batch Dec W4" />
        </div>
        <div className="modal-actions">
          <button type="button" className="btn btn-outline" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn btn-emerald" disabled={busy}>
            {busy ? 'Recording...' : 'Record Payout'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export function AdjustmentModal({
  seller,
  onClose,
  onSubmit,
}: {
  seller: AdminBalanceRow;
  onClose: () => void;
  onSubmit: (payload: {
    entry_type: 'refund_debit' | 'manual_credit' | 'manual_debit' | 'recovery_credit';
    amount_paise: number;
    reason_note: string;
    idempotency_key: string;
  }) => Promise<void>;
}) {
  const [entryType, setEntryType] = useState<'refund_debit' | 'manual_credit' | 'manual_debit' | 'recovery_credit'>('manual_credit');
  const [amountRupees, setAmountRupees] = useState('');
  const [reason, setReason] = useState('');
  const [idemKey] = useState(() => generateIdempotencyKey(`adj_${seller.id}`));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    const absPaise = Math.round(Math.abs(Number(amountRupees)) * 100);
    if (!Number.isFinite(absPaise) || absPaise <= 0) {
      setError('Enter a valid non-zero amount in INR.');
      return;
    }
    const signedPaise = entryType === 'refund_debit' || entryType === 'manual_debit' ? -absPaise : absPaise;
    setBusy(true);
    setError(null);
    try {
      await onSubmit({ entry_type: entryType, amount_paise: signedPaise, reason_note: reason.trim(), idempotency_key: idemKey });
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to post adjustment.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title="Post Ledger Adjustment" subtitle={`${seller.name} · Current balance: ${formatInr(seller.balance_paise)}`} onClose={onClose}>
      <form onSubmit={submit} className="form-grid">
        {error && <ErrorBanner message={error} />}
        <div className="form-row">
          <div className="field">
            <label>Entry Type *</label>
            <select value={entryType} onChange={(e) => setEntryType(e.target.value as 'refund_debit' | 'manual_credit' | 'manual_debit' | 'recovery_credit')}>
              <option value="manual_credit">Manual Credit (+)</option>
              <option value="recovery_credit">Recovery Received (+)</option>
              <option value="refund_debit">Refund Chargeback (-)</option>
              <option value="manual_debit">Manual Debit (-)</option>
            </select>
          </div>
          <div className="field">
            <label>Amount (INR) *</label>
            <input required type="number" step="0.01" min="0.01" value={amountRupees} onChange={(e) => setAmountRupees(e.target.value)} />
          </div>
        </div>
        <div className="field">
          <label>Reason Note *</label>
          <input required minLength={3} maxLength={300} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Mandatory audit explanation" />
        </div>
        <div className="modal-actions">
          <button type="button" className="btn btn-outline" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn btn-primary" disabled={busy}>
            {busy ? 'Posting...' : 'Post Immutable Entry'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export function SellerLedgerModal({
  seller,
  entries,
  loading,
  onClose,
}: {
  seller: AdminBalanceRow;
  entries: LedgerEntryRow[];
  loading: boolean;
  onClose: () => void;
}) {
  return (
    <Modal title={`Ledger — ${seller.name}`} subtitle={`Current balance: ${formatInr(seller.balance_paise)}`} onClose={onClose}>
      {loading ? (
        <p style={{ fontSize: 13, color: 'var(--ay-muted)' }}>Loading ledger entries...</p>
      ) : entries.length === 0 ? (
        <p style={{ fontSize: 13, color: 'var(--ay-muted)' }}>No ledger entries recorded for this seller.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Date</th>
                <th>Type</th>
                <th>Amount</th>
                <th>After</th>
                <th>Reason</th>
              </tr>
            </thead>
            <tbody>
              {entries.map((entry) => (
                <tr key={entry.id}>
                  <td>{formatDateTime(entry.created_at)}</td>
                  <td><StatusPill status="neutral" label={entry.entry_type.replace(/_/g, ' ').toUpperCase()} /></td>
                  <td className="mono" style={{ color: entry.amount_paise < 0 ? 'var(--ay-danger)' : 'var(--ay-emerald)', fontWeight: 700 }}>
                    {formatInr(entry.amount_paise)}
                  </td>
                  <td className="mono">{formatInr(entry.balance_after_paise)}</td>
                  <td>{entry.reason_note}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Modal>
  );
}
