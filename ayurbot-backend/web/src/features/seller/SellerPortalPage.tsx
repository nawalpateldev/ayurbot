import React from 'react';

/**
 * Seller Web Portal (/seller/*) — housed under src/features/seller/
 * to match the backend seller/ naming (Composer reserves api/vendor/).
 */
export function SellerPortalPage() {
  return (
    <section style={{ display: 'grid', gap: 20 }}>
      <div className="card">
        <h1 style={{ margin: '0 0 6px' }}>Seller Web Portal</h1>
        <p style={{ margin: 0, color: 'var(--ay-muted)' }}>
          Manage clinics, bulk CSV inventory, order packing slips, photo review replies, and read-only payout ledger.
        </p>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: 16 }}>
        <div className="card">
          <div style={{ fontSize: 13, color: 'var(--ay-muted)' }}>Net Payout Balance</div>
          <div style={{ fontSize: 28, fontWeight: 700, margin: '6px 0' }}>₹14,250.00</div>
          <span className="pill pill-pos">Transfer Due (+)</span>
        </div>
        <div className="card">
          <div style={{ fontSize: 13, color: 'var(--ay-muted)' }}>Low-Stock Alerts (1–5)</div>
          <div style={{ fontSize: 28, fontWeight: 700, margin: '6px 0' }}>2</div>
          <span className="pill pill-hold">Restock Soon</span>
        </div>
        <div className="card">
          <div style={{ fontSize: 13, color: 'var(--ay-muted)' }}>Pending Admin Moderation</div>
          <div style={{ fontSize: 28, fontWeight: 700, margin: '6px 0' }}>1</div>
          <span className="pill pill-neutral">Awaiting Review</span>
        </div>
      </div>

      <div className="card">
        <h2 style={{ marginTop: 0 }}>Endpoints Wired to Laravel API</h2>
        <ul>
          <li><code>GET /api/v1/seller/medicines?stock=low|out</code> — Inventory & bulk CSV workflow</li>
          <li><code>GET /api/v1/seller/finance/summary</code> — Read-only earnings, fees, refunds & balance</li>
          <li><code>GET /api/v1/seller/finance/ledger</code> — Immutable ledger statement</li>
          <li><code>GET /api/v1/seller/finance/payouts</code> — Bank/UPI UTR payout history</li>
        </ul>
      </div>
    </section>
  );
}
