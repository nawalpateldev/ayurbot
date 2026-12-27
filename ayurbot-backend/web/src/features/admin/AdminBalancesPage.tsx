import React, { useMemo, useState } from 'react';

type BalanceStatus = 'all' | 'transfer_due' | 'recovery_due' | 'on_hold' | 'settled';

interface SellerBalanceRow {
  id: number;
  name: string;
  region: string;
  balancePaise: number;
  status: Exclude<BalanceStatus, 'all'>;
  holdReason?: string;
}

const SAMPLE_ROWS: SellerBalanceRow[] = [
  { id: 1, name: 'Kottakkal Heritage Vaidyasala', region: 'Kottakkal, Kerala', balancePaise: 1425000, status: 'transfer_due' },
  { id: 2, name: 'Dr. Rajesh Joshi Ayurvedalaya', region: 'Jaipur, Rajasthan', balancePaise: -245000, status: 'recovery_due' },
  {
    id: 3,
    name: 'Rishikesh Botanical Rasayana Lab',
    region: 'Rishikesh, Uttarakhand',
    balancePaise: 680000,
    status: 'on_hold',
    holdReason: 'Pending renewed GMP batch certificate',
  },
  { id: 4, name: 'Narmada Herbal Pharmacy', region: 'Indore, Madhya Pradesh', balancePaise: 0, status: 'settled' },
];

const formatInr = (paise: number) =>
  new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(paise / 100);

export function AdminBalancesPage() {
  const [filter, setFilter] = useState<BalanceStatus>('all');
  const filtered = useMemo(
    () => (filter === 'all' ? SAMPLE_ROWS : SAMPLE_ROWS.filter((r) => r.status === filter)),
    [filter]
  );

  const badge = (row: SellerBalanceRow) => {
    switch (row.status) {
      case 'transfer_due':
        return <span className="pill pill-pos">Transfer Due (+)</span>;
      case 'recovery_due':
        return <span className="pill pill-neg">Recovery Due (-)</span>;
      case 'on_hold':
        return <span className="pill pill-hold">On Hold</span>;
      default:
        return <span className="pill pill-neutral">Settled</span>;
    }
  };

  return (
    <section style={{ display: 'grid', gap: 20 }}>
      <div className="card">
        <h1 style={{ margin: '0 0 6px' }}>Admin Dashboard — Seller Payments & Balance Reports</h1>
        <p style={{ margin: 0, color: 'var(--ay-muted)' }}>
          Track positive payables, negative recovery balances, refund debits, holds, and UTR transfers (Web-Only).
        </p>
      </div>

      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        {(['all', 'transfer_due', 'recovery_due', 'on_hold', 'settled'] as BalanceStatus[]).map((key) => (
          <button
            key={key}
            type="button"
            onClick={() => setFilter(key)}
            style={{
              padding: '8px 14px',
              borderRadius: 999,
              border: '1px solid var(--ay-border)',
              background: filter === key ? 'var(--ay-obsidian)' : 'var(--ay-surface)',
              color: filter === key ? '#FFFFFF' : 'var(--ay-obsidian)',
              cursor: 'pointer',
              fontWeight: 600,
            }}
          >
            {key.replace('_', ' ').toUpperCase()}
          </button>
        ))}
      </div>

      <div className="card" style={{ overflowX: 'auto' }}>
        <table>
          <thead>
            <tr>
              <th>Seller / Vaidhya</th>
              <th>Region</th>
              <th>Balance</th>
              <th>Status</th>
              <th>Notes</th>
            </tr>
          </thead>
          <tbody>
            {filtered.map((row) => (
              <tr key={row.id}>
                <td><strong>{row.name}</strong></td>
                <td>{row.region}</td>
                <td style={{ fontWeight: 700, color: row.balancePaise < 0 ? 'var(--ay-danger)' : 'var(--ay-obsidian)' }}>
                  {formatInr(row.balancePaise)}
                </td>
                <td>{badge(row)}</td>
                <td style={{ color: 'var(--ay-muted)' }}>{row.holdReason ?? '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
