import React, { useMemo, useState } from 'react';
import { KpiCard, StatusPill } from '../../components/PortalUi';
import { apiRequest, downloadCsv, formatInr } from '../../lib/api';
import type { AdminBalanceReport, AdminBalanceRow, LedgerEntryRow, PaginatedResponse } from '../../lib/types';
import { AdjustmentModal, ModerationNoteModal, PayoutModal, SellerLedgerModal } from './AdminModals';

type BalanceStatus = 'all' | 'transfer_due' | 'recovery_due' | 'on_hold' | 'settled';

export function AdminBalancesPage({
  report,
  token,
  onUnauthorized,
  onRefresh,
  onNotify,
  onError,
}: {
  report: AdminBalanceReport | null;
  token: string;
  onUnauthorized: () => void;
  onRefresh: () => Promise<void>;
  onNotify: (msg: string) => void;
  onError: (msg: string) => void;
}) {
  const [filter, setFilter] = useState<BalanceStatus>('all');
  const [payoutTarget, setPayoutTarget] = useState<AdminBalanceRow | null>(null);
  const [adjustTarget, setAdjustTarget] = useState<AdminBalanceRow | null>(null);
  const [holdTarget, setHoldTarget] = useState<AdminBalanceRow | null>(null);
  const [ledgerTarget, setLedgerTarget] = useState<AdminBalanceRow | null>(null);
  const [ledgerEntries, setLedgerEntries] = useState<LedgerEntryRow[]>([]);
  const [ledgerLoading, setLedgerLoading] = useState(false);

  const rows = report?.rows ?? [];
  const filtered = useMemo(
    () => (filter === 'all' ? rows : rows.filter((r) => r.balance_status === filter)),
    [rows, filter]
  );

  const openLedger = async (row: AdminBalanceRow) => {
    setLedgerTarget(row);
    setLedgerLoading(true);
    try {
      const res = await apiRequest<PaginatedResponse<LedgerEntryRow>>(`/api/v1/admin/sellers/${row.id}/ledger`, {
        token,
        onUnauthorized,
      });
      setLedgerEntries(res.data);
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Unable to load seller ledger.');
    } finally {
      setLedgerLoading(false);
    }
  };

  const releaseHold = async (row: AdminBalanceRow) => {
    try {
      await apiRequest(`/api/v1/admin/sellers/${row.id}/hold`, {
        method: 'DELETE',
        token,
        onUnauthorized,
      });
      onNotify(`Released payout hold for ${row.name}.`);
      await onRefresh();
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Unable to release payout hold.');
    }
  };

  const exportCsv = () => {
    downloadCsv(
      'ayurbot-seller-balances.csv',
      ['Seller ID', 'Seller Name', 'Region', 'Balance INR', 'Status', 'Hold Reason'],
      filtered.map((r) => [
        r.id,
        r.name,
        r.region,
        (r.balance_paise / 100).toFixed(2),
        r.balance_status,
        r.payout_hold_reason ?? '',
      ])
    );
  };

  return (
    <div style={{ display: 'grid', gap: 14 }}>
      <div className="kpi-grid">
        <KpiCard label="Total Payable (+)" value={formatInr(report?.kpis.total_payable_paise ?? 0)} tone="pos" />
        <KpiCard label="Total Recoverable (-)" value={formatInr(report?.kpis.total_recoverable_paise ?? 0)} tone="neg" />
        <KpiCard label="On Hold" value={report?.kpis.on_hold_count ?? 0} tone="hold" />
        <KpiCard label="Settled" value={report?.kpis.settled_count ?? 0} />
      </div>

      <div className="card" style={{ display: 'grid', gap: 14 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
          <div className="chip-row">
            {(['all', 'transfer_due', 'recovery_due', 'on_hold', 'settled'] as BalanceStatus[]).map((key) => (
              <button key={key} type="button" className={`chip ${filter === key ? 'active' : ''}`} onClick={() => setFilter(key)}>
                {key.replace(/_/g, ' ').toUpperCase()}
              </button>
            ))}
          </div>
          <button type="button" className="btn btn-outline btn-sm" onClick={exportCsv} disabled={filtered.length === 0}>
            Export CSV
          </button>
        </div>

        {filtered.length === 0 ? (
          <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No sellers match this balance filter.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Seller / Vaidhya</th>
                  <th>Region</th>
                  <th>Balance</th>
                  <th>Status</th>
                  <th>Hold Reason</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((row) => (
                  <tr key={row.id}>
                    <td><strong>{row.name}</strong></td>
                    <td>{row.region}</td>
                    <td className="mono" style={{ fontWeight: 700, color: row.balance_paise < 0 ? 'var(--ay-danger)' : 'var(--ay-obsidian)' }}>
                      {formatInr(row.balance_paise)}
                    </td>
                    <td><StatusPill status={row.balance_status} /></td>
                    <td style={{ color: 'var(--ay-muted)' }}>{row.payout_hold_reason ?? '—'}</td>
                    <td>
                      <div className="chip-row">
                        <button type="button" className="btn btn-outline btn-sm" onClick={() => void openLedger(row)}>Ledger</button>
                        <button type="button" className="btn btn-outline btn-sm" onClick={() => setAdjustTarget(row)}>Adjust</button>
                        {!row.payout_hold && row.balance_paise > 0 && (
                          <button type="button" className="btn btn-emerald btn-sm" onClick={() => setPayoutTarget(row)}>Pay UTR</button>
                        )}
                        {row.payout_hold ? (
                          <button type="button" className="btn btn-gold btn-sm" onClick={() => void releaseHold(row)}>Release Hold</button>
                        ) : (
                          <button type="button" className="btn btn-danger btn-sm" onClick={() => setHoldTarget(row)}>Hold</button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {payoutTarget && (
        <PayoutModal
          seller={payoutTarget}
          onClose={() => setPayoutTarget(null)}
          onSubmit={async (payload) => {
            await apiRequest(`/api/v1/admin/sellers/${payoutTarget.id}/payouts`, { method: 'POST', token, body: payload, onUnauthorized });
            onNotify(`Recorded UTR payout ${payload.utr_reference} for ${payoutTarget.name}.`);
            await onRefresh();
          }}
        />
      )}
      {adjustTarget && (
        <AdjustmentModal
          seller={adjustTarget}
          onClose={() => setAdjustTarget(null)}
          onSubmit={async (payload) => {
            await apiRequest(`/api/v1/admin/sellers/${adjustTarget.id}/adjustments`, { method: 'POST', token, body: payload, onUnauthorized });
            onNotify(`Posted ${payload.entry_type.replace(/_/g, ' ')} for ${adjustTarget.name}.`);
            await onRefresh();
          }}
        />
      )}
      {holdTarget && (
        <ModerationNoteModal
          title="Place Payout Hold"
          subtitle={`Freeze outbound transfers for ${holdTarget.name}.`}
          requireNote
          confirmLabel="Place Hold"
          confirmTone="danger"
          onClose={() => setHoldTarget(null)}
          onConfirm={async (reason) => {
            await apiRequest(`/api/v1/admin/sellers/${holdTarget.id}/hold`, { method: 'POST', token, body: { reason }, onUnauthorized });
            onNotify(`Placed payout hold on ${holdTarget.name}.`);
            await onRefresh();
          }}
        />
      )}
      {ledgerTarget && (
        <SellerLedgerModal
          seller={ledgerTarget}
          entries={ledgerEntries}
          loading={ledgerLoading}
          onClose={() => setLedgerTarget(null)}
        />
      )}
    </div>
  );
}
