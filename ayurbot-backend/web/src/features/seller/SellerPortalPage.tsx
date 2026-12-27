import React, { useCallback, useEffect, useState } from 'react';
import { PortalLoginCard } from '../../components/PortalLoginCard';
import { EmptyPanel, ErrorBanner, KpiCard, StatusPill } from '../../components/PortalUi';
import { apiRequest, downloadCsv, formatDateTime, formatInr } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import type {
  ConsultationRequestRow,
  LedgerEntryRow,
  MedicineRow,
  PaginatedResponse,
  PayoutRow,
  SellerClinic,
  SellerFinanceSummary,
} from '../../lib/types';
import { ClinicFormModal, MedicineFormModal } from './SellerModals';

type SellerTab = 'clinics' | 'medicines' | 'consults' | 'finance';

/**
 * Seller Web Portal (/seller/*) — housed under src/features/seller/
 * to match the backend seller/ naming (Composer reserves api/vendor/).
 */
export function SellerPortalPage() {
  const { user, token, clearSession } = useAuth();
  const [tab, setTab] = useState<SellerTab>('clinics');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [clinics, setClinics] = useState<SellerClinic[]>([]);
  const [medicines, setMedicines] = useState<MedicineRow[]>([]);
  const [medFilter, setMedFilter] = useState<'all' | 'low' | 'out' | 'pending' | 'approved' | 'rejected'>('all');
  const [consults, setConsults] = useState<ConsultationRequestRow[]>([]);
  const [summary, setSummary] = useState<SellerFinanceSummary | null>(null);
  const [ledger, setLedger] = useState<LedgerEntryRow[]>([]);
  const [payouts, setPayouts] = useState<PayoutRow[]>([]);

  const [clinicModal, setClinicModal] = useState<SellerClinic | 'new' | null>(null);
  const [medModal, setMedModal] = useState<MedicineRow | 'new' | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  const loadAll = useCallback(async () => {
    if (!token || user?.role !== 'seller') return;
    setLoading(true);
    setError(null);
    try {
      const medQuery =
        medFilter === 'low' || medFilter === 'out'
          ? `?stock=${medFilter}`
          : medFilter === 'all'
            ? ''
            : `?status=${medFilter}`;

      const [cRes, mRes, qRes, fRes, lRes, pRes] = await Promise.all([
        apiRequest<{ data: SellerClinic[] }>('/api/v1/seller/clinics', { token, onUnauthorized: clearSession }),
        apiRequest<PaginatedResponse<MedicineRow>>(`/api/v1/seller/medicines${medQuery}`, { token, onUnauthorized: clearSession }),
        apiRequest<PaginatedResponse<ConsultationRequestRow>>('/api/v1/seller/consultations', { token, onUnauthorized: clearSession }),
        apiRequest<SellerFinanceSummary>('/api/v1/seller/finance/summary', { token, onUnauthorized: clearSession }),
        apiRequest<PaginatedResponse<LedgerEntryRow>>('/api/v1/seller/finance/ledger', { token, onUnauthorized: clearSession }),
        apiRequest<PaginatedResponse<PayoutRow>>('/api/v1/seller/finance/payouts', { token, onUnauthorized: clearSession }),
      ]);
      setClinics(cRes.data);
      setMedicines(mRes.data);
      setConsults(qRes.data);
      setSummary(fRes);
      setLedger(lRes.data);
      setPayouts(pRes.data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load Seller Portal data.');
    } finally {
      setLoading(false);
    }
  }, [token, user?.role, medFilter, clearSession]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  if (!user || !token) {
    return (
      <PortalLoginCard
        portalLabel="SELLER PORTAL"
        description="Manage clinics, DMRA-screened Ayurvedic medicines, consultation requests, and your read-only payout ledger."
        allowedHint="Restricted to verified Seller accounts."
      />
    );
  }

  if (user.role !== 'seller') {
    return (
      <EmptyPanel
        title="Seller Account Required"
        subtitle={`You are currently signed in as ${user.email} (${user.role}). Switch to the Admin Dashboard or sign out to use a Seller account.`}
      />
    );
  }

  const lowStockCount = medicines.filter((m) => m.stock_qty >= 1 && m.stock_qty <= 5).length;
  const pendingMedCount = medicines.filter((m) => m.approval_status === 'pending').length;
  const pendingConsultCount = consults.filter((c) => c.status === 'pending').length;

  const handleSaveClinic = async (payload: Record<string, unknown>) => {
    if (clinicModal && clinicModal !== 'new') {
      await apiRequest(`/api/v1/seller/clinics/${clinicModal.id}`, { method: 'PUT', token, body: payload, onUnauthorized: clearSession });
      setNotice('Clinic updated and resubmitted for Admin review.');
    } else {
      await apiRequest('/api/v1/seller/clinics', { method: 'POST', token, body: payload, onUnauthorized: clearSession });
      setNotice('New clinic registered and queued for Admin review.');
    }
    await loadAll();
  };

  const handleSaveMedicine = async (payload: Record<string, unknown>) => {
    if (medModal && medModal !== 'new') {
      await apiRequest(`/api/v1/seller/medicines/${medModal.id}`, { method: 'PUT', token, body: payload, onUnauthorized: clearSession });
      setNotice('Medicine updated and returned to Admin moderation.');
    } else {
      await apiRequest('/api/v1/seller/medicines', { method: 'POST', token, body: payload, onUnauthorized: clearSession });
      setNotice('Medicine submitted for Admin moderation.');
    }
    await loadAll();
  };

  const handleDeleteMedicine = async (med: MedicineRow) => {
    if (!window.confirm(`Delete "${med.name}" from your catalog?`)) return;
    setBusyId(med.id);
    setError(null);
    try {
      await apiRequest(`/api/v1/seller/medicines/${med.id}`, { method: 'DELETE', token, onUnauthorized: clearSession });
      setNotice(`Deleted "${med.name}".`);
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to delete medicine.');
    } finally {
      setBusyId(null);
    }
  };

  const handleConsultDecision = async (row: ConsultationRequestRow, status: 'accepted' | 'declined') => {
    setBusyId(row.id);
    setError(null);
    try {
      await apiRequest(`/api/v1/seller/consultations/${row.id}`, {
        method: 'PATCH',
        token,
        body: { status },
        onUnauthorized: clearSession,
      });
      setNotice(`Consultation request #${row.id} marked ${status}.`);
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to update consultation request.');
    } finally {
      setBusyId(null);
    }
  };

  const exportMedicinesCsv = () => {
    downloadCsv(
      'ayurbot-seller-medicines.csv',
      ['ID', 'Seller', 'Name', 'Brand', 'Category', 'Dosha', 'Price INR', 'Stock', 'Pack', 'Status'],
      medicines.map((m) => [
        m.id,
        m.seller_name ?? '',
        m.name,
        m.brand_name ?? '',
        m.category,
        m.dosha_suitability,
        (m.price_paise / 100).toFixed(2),
        m.stock_qty,
        m.unit_label,
        m.approval_status,
      ])
    );
  };

  return (
    <div className="ay-portal-layout">
      <aside className="ay-sidebar" aria-label="Seller Portal navigation">
        <div style={{ padding: '6px 10px 10px', borderBottom: '1px solid var(--ay-border)', marginBottom: 4 }}>
          <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--ay-gold)', letterSpacing: '0.05em' }}>SELLER PORTAL</div>
          <div style={{ fontSize: 13, fontWeight: 700 }}>{user.name}</div>
          <div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{user.email}</div>
        </div>
        <button type="button" className={`ay-tab-btn ${tab === 'clinics' ? 'active' : ''}`} onClick={() => setTab('clinics')}>
          <span>Clinics & Overview</span>
          <span className="ay-tab-count">{clinics.length}</span>
        </button>
        <button type="button" className={`ay-tab-btn ${tab === 'medicines' ? 'active' : ''}`} onClick={() => setTab('medicines')}>
          <span>Medicines & DMRA</span>
          <span className="ay-tab-count">{medicines.length}</span>
        </button>
        <button type="button" className={`ay-tab-btn ${tab === 'consults' ? 'active' : ''}`} onClick={() => setTab('consults')}>
          <span>Consult Requests</span>
          <span className="ay-tab-count">{pendingConsultCount}</span>
        </button>
        <button type="button" className={`ay-tab-btn ${tab === 'finance' ? 'active' : ''}`} onClick={() => setTab('finance')}>
          <span>Earnings & Ledger</span>
        </button>
      </aside>

      <section style={{ display: 'grid', gap: 16 }}>
        <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
          <div>
            <h1 style={{ margin: '0 0 4px', fontSize: 22 }}>Ayurbot Seller Web Portal</h1>
            <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>
              Live moderation status, DMRA 1954 compliance screening, consultation requests, and payout statements.
            </p>
          </div>
          <div className="chip-row">
            <button type="button" className="btn btn-outline btn-sm" onClick={() => void loadAll()} disabled={loading}>
              {loading ? 'Refreshing...' : 'Refresh'}
            </button>
            <button type="button" className="btn btn-outline btn-sm" onClick={() => setClinicModal('new')}>
              + Register Clinic
            </button>
            <button type="button" className="btn btn-primary btn-sm" onClick={() => setMedModal('new')} disabled={clinics.length === 0}>
              + Add Medicine
            </button>
          </div>
        </div>

        {error && <ErrorBanner message={error} onRetry={() => void loadAll()} />}
        {notice && <div className="alert alert-success">{notice}</div>}

        <div className="kpi-grid">
          <KpiCard
            label="Net Payout Balance"
            value={summary ? formatInr(summary.current_balance_paise) : '—'}
            tone={summary && summary.current_balance_paise < 0 ? 'neg' : summary && summary.current_balance_paise > 0 ? 'pos' : 'neutral'}
            hint={summary?.payout_hold ? 'Payouts on Hold' : summary?.balance_status.replace(/_/g, ' ').toUpperCase()}
          />
          <KpiCard label="Low Stock (1–5)" value={lowStockCount} tone={lowStockCount > 0 ? 'hold' : 'neutral'} hint="Restock soon" />
          <KpiCard label="Pending Moderation" value={pendingMedCount} hint="Awaiting Admin review" />
          <KpiCard label="Pending Consults" value={pendingConsultCount} tone={pendingConsultCount > 0 ? 'hold' : 'neutral'} hint="Consent-based requests" />
        </div>

        {tab === 'clinics' && (
          clinics.length === 0 && !loading ? (
            <EmptyPanel
              title="No clinics registered yet"
              subtitle="Register your Ayurvedic clinic, Vaidhya profile, or GMP manufacturing unit to start submitting formulations."
              action={<button type="button" className="btn btn-primary" onClick={() => setClinicModal('new')}>Register Clinic</button>}
            />
          ) : (
            <div style={{ display: 'grid', gap: 12 }}>
              {clinics.map((c) => (
                <div key={c.id} className="card" style={{ display: 'grid', gap: 10 }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: 12, flexWrap: 'wrap' }}>
                    <div>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
                        <strong style={{ fontSize: 16 }}>{c.name}</strong>
                        <StatusPill status={c.approval_status} />
                        {c.payout_hold && <StatusPill status="on_hold" label="PAYOUT HOLD" />}
                      </div>
                      <div style={{ fontSize: 13, color: 'var(--ay-muted)', marginTop: 4 }}>
                        {c.seller_type.toUpperCase()} · {c.specialty} · {c.region} · License: <span className="mono">{c.license_number}</span>
                      </div>
                    </div>
                    <button type="button" className="btn btn-outline btn-sm" onClick={() => setClinicModal(c)}>
                      Edit Clinic
                    </button>
                  </div>
                  {c.moderation_note && (
                    <div className="alert alert-warn"><strong>Admin Note:</strong> {c.moderation_note}</div>
                  )}
                  {c.payout_hold && c.payout_hold_reason && (
                    <div className="alert alert-error"><strong>Payout Hold:</strong> {c.payout_hold_reason}</div>
                  )}
                </div>
              ))}
            </div>
          )
        )}

        {tab === 'medicines' && (
          <div className="card" style={{ display: 'grid', gap: 14 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
              <div className="chip-row">
                {(['all', 'low', 'out', 'pending', 'approved', 'rejected'] as const).map((key) => (
                  <button key={key} type="button" className={`chip ${medFilter === key ? 'active' : ''}`} onClick={() => setMedFilter(key)}>
                    {key === 'low' ? 'Low Stock (1–5)' : key === 'out' ? 'Out of Stock' : key.toUpperCase()}
                  </button>
                ))}
              </div>
              <button type="button" className="btn btn-outline btn-sm" onClick={exportMedicinesCsv} disabled={medicines.length === 0}>
                Export CSV
              </button>
            </div>
            {medicines.length === 0 ? (
              <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No medicines match this filter.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Medicine</th>
                      <th>Category / Dosha</th>
                      <th>Price</th>
                      <th>Stock</th>
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {medicines.map((m) => (
                      <tr key={m.id}>
                        <td>
                          <strong>{m.name}</strong>
                          <div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{m.seller_name} · {m.unit_label}</div>
                          {m.moderation_note && <div style={{ fontSize: 12, color: 'var(--ay-danger)', marginTop: 3 }}>Note: {m.moderation_note}</div>}
                        </td>
                        <td>{m.category} / {m.dosha_suitability}</td>
                        <td className="mono">{formatInr(m.price_paise)}</td>
                        <td className="mono" style={{ color: m.stock_qty === 0 ? 'var(--ay-danger)' : m.stock_qty <= 5 ? 'var(--ay-warn)' : 'inherit', fontWeight: 700 }}>
                          {m.stock_qty}
                        </td>
                        <td><StatusPill status={m.approval_status} /></td>
                        <td>
                          <div className="chip-row">
                            <button type="button" className="btn btn-outline btn-sm" onClick={() => setMedModal(m)}>Edit</button>
                            <button type="button" className="btn btn-outline btn-sm" disabled={busyId === m.id} onClick={() => void handleDeleteMedicine(m)}>Delete</button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}

        {tab === 'consults' && (
          <div className="card" style={{ display: 'grid', gap: 12 }}>
            <h2 style={{ margin: 0, fontSize: 17 }}>Consent-Based Consultation Requests</h2>
            {consults.length === 0 ? (
              <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No consultation requests received yet.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Patient</th>
                      <th>Vaidhya</th>
                      <th>Preferred Slot</th>
                      <th>Language</th>
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {consults.map((q) => (
                      <tr key={q.id}>
                        <td className="mono">#{q.id}</td>
                        <td>
                          <strong>{q.full_name}</strong>
                          <div style={{ fontSize: 12, color: 'var(--ay-muted)' }} className="mono">{q.phone}</div>
                        </td>
                        <td>{q.vaidhya_name}</td>
                        <td>{formatDateTime(q.preferred_time)}</td>
                        <td>{q.preferred_language}</td>
                        <td><StatusPill status={q.status} /></td>
                        <td>
                          {q.status === 'pending' ? (
                            <div className="chip-row">
                              <button type="button" className="btn btn-emerald btn-sm" disabled={busyId === q.id} onClick={() => void handleConsultDecision(q, 'accepted')}>Accept</button>
                              <button type="button" className="btn btn-danger btn-sm" disabled={busyId === q.id} onClick={() => void handleConsultDecision(q, 'declined')}>Decline</button>
                            </div>
                          ) : '—'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}

        {tab === 'finance' && (
          <div style={{ display: 'grid', gap: 14 }}>
            <div className="kpi-grid">
              <KpiCard label="Gross Sales" value={summary ? formatInr(summary.gross_sales_paise) : '—'} tone="pos" />
              <KpiCard label="Platform & Taxes" value={summary ? formatInr(summary.fees_paise) : '—'} />
              <KpiCard label="Refund Debits" value={summary ? formatInr(summary.refunds_paise) : '—'} tone="neg" />
              <KpiCard label="Payouts Settled" value={summary ? formatInr(summary.payouts_paise) : '—'} />
            </div>

            <div className="card">
              <h2 style={{ margin: '0 0 12px', fontSize: 17 }}>Immutable Ledger Statement</h2>
              {ledger.length === 0 ? (
                <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No ledger entries recorded yet.</p>
              ) : (
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Date</th>
                        <th>Type</th>
                        <th>Amount</th>
                        <th>Balance After</th>
                        <th>Note</th>
                      </tr>
                    </thead>
                    <tbody>
                      {ledger.map((e) => (
                        <tr key={e.id}>
                          <td>{formatDateTime(e.created_at)}</td>
                          <td><StatusPill status="neutral" label={e.entry_type.replace(/_/g, ' ').toUpperCase()} /></td>
                          <td className="mono" style={{ color: e.amount_paise < 0 ? 'var(--ay-danger)' : 'var(--ay-emerald)', fontWeight: 700 }}>
                            {formatInr(e.amount_paise)}
                          </td>
                          <td className="mono">{formatInr(e.balance_after_paise)}</td>
                          <td>{e.reason_note}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="card">
              <h2 style={{ margin: '0 0 12px', fontSize: 17 }}>Payout & UTR History</h2>
              {payouts.length === 0 ? (
                <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No payouts recorded yet.</p>
              ) : (
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Settled</th>
                        <th>Amount</th>
                        <th>Method</th>
                        <th>UTR Reference</th>
                        <th>Status</th>
                        <th>Note</th>
                      </tr>
                    </thead>
                    <tbody>
                      {payouts.map((p) => (
                        <tr key={p.id}>
                          <td>{formatDateTime(p.settled_at ?? p.created_at)}</td>
                          <td className="mono">{formatInr(p.amount_paise)}</td>
                          <td>{p.method.toUpperCase()}</td>
                          <td className="mono">{p.utr_reference ?? '—'}</td>
                          <td><StatusPill status={p.status} /></td>
                          <td>{p.reason_note}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        )}
      </section>

      {clinicModal !== null && (
        <ClinicFormModal
          existing={clinicModal === 'new' ? null : clinicModal}
          onClose={() => setClinicModal(null)}
          onSave={handleSaveClinic}
        />
      )}
      {medModal !== null && (
        <MedicineFormModal
          clinics={clinics}
          existing={medModal === 'new' ? null : medModal}
          onClose={() => setMedModal(null)}
          onSave={handleSaveMedicine}
        />
      )}
    </div>
  );
}
