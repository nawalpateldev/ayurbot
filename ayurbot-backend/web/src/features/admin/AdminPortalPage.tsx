import React, { useCallback, useEffect, useState } from 'react';
import { PortalLoginCard } from '../../components/PortalLoginCard';
import { EmptyPanel, ErrorBanner, KpiCard, StatusPill } from '../../components/PortalUi';
import { apiRequest, formatDateTime, formatInr } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import type {
  AdminBalanceReport,
  AdminOverview,
  AuditLogRow,
  CredentialRow,
  MedicineRow,
  PaginatedResponse,
  SellerClinic,
} from '../../lib/types';
import { AdminBalancesPage } from './AdminBalancesPage';
import { CredentialSubmitModal, ModerationNoteModal } from './AdminModals';

type AdminTab = 'overview' | 'sellers' | 'medicines' | 'credentials' | 'balances' | 'audit';

export function AdminPortalPage() {
  const { user, token, clearSession } = useAuth();
  const isFullAdmin = user?.role === 'admin' || user?.role === 'super_admin';
  const isFinanceAllowed = isFullAdmin || user?.role === 'finance_admin';

  const [tab, setTab] = useState<AdminTab>('overview');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [overview, setOverview] = useState<AdminOverview | null>(null);
  const [sellers, setSellers] = useState<SellerClinic[]>([]);
  const [sellerFilter, setSellerFilter] = useState<'all' | 'pending' | 'approved' | 'rejected' | 'suspended'>('all');
  const [medicines, setMedicines] = useState<MedicineRow[]>([]);
  const [medFilter, setMedFilter] = useState<'all' | 'pending' | 'approved' | 'rejected'>('all');
  const [credentials, setCredentials] = useState<CredentialRow[]>([]);
  const [balances, setBalances] = useState<AdminBalanceReport | null>(null);
  const [auditLogs, setAuditLogs] = useState<AuditLogRow[]>([]);

  const [modModal, setModModal] = useState<{
    title: string;
    subtitle: string;
    requireNote: boolean;
    confirmLabel: string;
    tone: 'danger' | 'emerald' | 'primary';
    onConfirm: (note: string) => Promise<void>;
  } | null>(null);
  const [credSubmitTarget, setCredSubmitTarget] = useState<CredentialRow | null>(null);

  const loadAll = useCallback(async () => {
    if (!token || !isFinanceAllowed) return;
    setLoading(true);
    setError(null);
    try {
      const reqs: Array<Promise<unknown>> = [
        apiRequest<AdminOverview>('/api/v1/admin/overview', { token, onUnauthorized: clearSession }),
        apiRequest<AdminBalanceReport>('/api/v1/admin/reports/seller-balances', { token, onUnauthorized: clearSession }),
        apiRequest<PaginatedResponse<AuditLogRow>>('/api/v1/admin/audit-logs', { token, onUnauthorized: clearSession }),
      ];

      if (isFullAdmin) {
        const sQuery = sellerFilter === 'all' ? '' : `?status=${sellerFilter}`;
        const mQuery = medFilter === 'all' ? '' : `?status=${medFilter}`;
        reqs.push(
          apiRequest<PaginatedResponse<SellerClinic>>(`/api/v1/admin/sellers${sQuery}`, { token, onUnauthorized: clearSession }),
          apiRequest<PaginatedResponse<MedicineRow>>(`/api/v1/admin/medicines${mQuery}`, { token, onUnauthorized: clearSession }),
          apiRequest<{ data: CredentialRow[] }>('/api/v1/admin/vaidhyas/credentials', { token, onUnauthorized: clearSession })
        );
      }

      const results = await Promise.all(reqs);
      setOverview(results[0] as AdminOverview);
      setBalances(results[1] as AdminBalanceReport);
      setAuditLogs((results[2] as PaginatedResponse<AuditLogRow>).data);

      if (isFullAdmin) {
        setSellers((results[3] as PaginatedResponse<SellerClinic>).data);
        setMedicines((results[4] as PaginatedResponse<MedicineRow>).data);
        setCredentials((results[5] as { data: CredentialRow[] }).data);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load Admin Dashboard data.');
    } finally {
      setLoading(false);
    }
  }, [token, isFullAdmin, isFinanceAllowed, sellerFilter, medFilter, clearSession]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  if (!user || !token) {
    return (
      <PortalLoginCard
        portalLabel="ADMIN DASHBOARD (WEB-ONLY)"
        description="Moderate sellers and formulations, verify practitioner credentials under dual control, reconcile settlements, and inspect the audit trail."
        allowedHint="Restricted to Admin, Finance Admin, and Super Admin accounts."
      />
    );
  }

  if (!isFinanceAllowed) {
    return (
      <EmptyPanel
        title="Administrator Access Required"
        subtitle={`You are signed in as ${user.email} (${user.role}). Switch to the Seller Portal or sign out to use an Admin account.`}
      />
    );
  }

  const moderateSeller = (seller: SellerClinic, nextStatus: 'approved' | 'rejected' | 'suspended') => {
    const requireNote = nextStatus !== 'approved';
    setModModal({
      title: `${nextStatus === 'approved' ? 'Approve' : nextStatus === 'rejected' ? 'Reject' : 'Suspend'} Seller`,
      subtitle: `${seller.name} — Syncs seller_approval_status across all linked medicines.`,
      requireNote,
      confirmLabel: nextStatus === 'approved' ? 'Approve Seller' : nextStatus === 'rejected' ? 'Reject Seller' : 'Suspend Seller',
      tone: nextStatus === 'approved' ? 'emerald' : 'danger',
      onConfirm: async (note) => {
        await apiRequest(`/api/v1/admin/sellers/${seller.id}/moderate`, {
          method: 'PATCH',
          token,
          body: { approval_status: nextStatus, moderation_note: note || null },
          onUnauthorized: clearSession,
        });
        setNotice(`Marked ${seller.name} as ${nextStatus}.`);
        await loadAll();
      },
    });
  };

  const moderateMedicine = (med: MedicineRow, nextStatus: 'approved' | 'rejected') => {
    setModModal({
      title: `${nextStatus === 'approved' ? 'Approve' : 'Reject'} Medicine`,
      subtitle: `${med.name} by ${med.seller_name ?? 'seller'}`,
      requireNote: nextStatus === 'rejected',
      confirmLabel: nextStatus === 'approved' ? 'Approve Medicine' : 'Reject Medicine',
      tone: nextStatus === 'approved' ? 'emerald' : 'danger',
      onConfirm: async (note) => {
        await apiRequest(`/api/v1/admin/medicines/${med.id}/moderate`, {
          method: 'PATCH',
          token,
          body: { approval_status: nextStatus, moderation_note: note || null },
          onUnauthorized: clearSession,
        });
        setNotice(`Marked "${med.name}" as ${nextStatus}.`);
        await loadAll();
      },
    });
  };

  const reviewCredential = (row: CredentialRow, nextStatus: 'approved' | 'rejected') => {
    setModModal({
      title: `${nextStatus === 'approved' ? 'Approve' : 'Reject'} Vaidhya Credential`,
      subtitle: `${row.seller_name} — Submitter cannot approve their own submission.`,
      requireNote: nextStatus === 'rejected',
      confirmLabel: nextStatus === 'approved' ? 'Approve Credential' : 'Reject Credential',
      tone: nextStatus === 'approved' ? 'emerald' : 'danger',
      onConfirm: async (note) => {
        await apiRequest(`/api/v1/admin/vaidhyas/${row.seller_id}/credential/review`, {
          method: 'PATCH',
          token,
          body: { status: nextStatus, reviewer_note: note || null },
          onUnauthorized: clearSession,
        });
        setNotice(`Credential for ${row.seller_name} marked ${nextStatus}.`);
        await loadAll();
      },
    });
  };

  return (
    <div className="ay-portal-layout">
      <aside className="ay-sidebar" aria-label="Admin Dashboard navigation">
        <div style={{ padding: '6px 10px 10px', borderBottom: '1px solid var(--ay-border)', marginBottom: 4 }}>
          <div style={{ fontSize: 11, fontWeight: 700, color: 'var(--ay-gold)', letterSpacing: '0.05em' }}>ADMIN (WEB-ONLY)</div>
          <div style={{ fontSize: 13, fontWeight: 700 }}>{user.name}</div>
          <div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{user.role.replace(/_/g, ' ').toUpperCase()}</div>
        </div>
        <button type="button" className={`ay-tab-btn ${tab === 'overview' ? 'active' : ''}`} onClick={() => setTab('overview')}>
          <span>Overview</span>
        </button>
        {isFullAdmin && (
          <>
            <button type="button" className={`ay-tab-btn ${tab === 'sellers' ? 'active' : ''}`} onClick={() => setTab('sellers')}>
              <span>Seller Queue</span>
              <span className="ay-tab-count">{overview?.sellers_pending ?? 0}</span>
            </button>
            <button type="button" className={`ay-tab-btn ${tab === 'medicines' ? 'active' : ''}`} onClick={() => setTab('medicines')}>
              <span>Medicine Queue</span>
              <span className="ay-tab-count">{overview?.medicines_pending ?? 0}</span>
            </button>
            <button type="button" className={`ay-tab-btn ${tab === 'credentials' ? 'active' : ''}`} onClick={() => setTab('credentials')}>
              <span>Vaidhya Credentials</span>
              <span className="ay-tab-count">{overview?.credentials_pending ?? 0}</span>
            </button>
          </>
        )}
        <button type="button" className={`ay-tab-btn ${tab === 'balances' ? 'active' : ''}`} onClick={() => setTab('balances')}>
          <span>Balances & Payouts</span>
          <span className="ay-tab-count">{overview?.payout_holds_active ?? 0}</span>
        </button>
        <button type="button" className={`ay-tab-btn ${tab === 'audit' ? 'active' : ''}`} onClick={() => setTab('audit')}>
          <span>Audit Log</span>
          <span className="ay-tab-count">{overview?.audit_events_count ?? 0}</span>
        </button>
      </aside>

      <section style={{ display: 'grid', gap: 16 }}>
        <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
          <div>
            <h1 style={{ margin: '0 0 4px', fontSize: 22 }}>Ayurbot Admin Web Dashboard</h1>
            <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>
              Govern marketplace approvals, dual-control practitioner credentials, settlements, and immutable audit history.
            </p>
          </div>
          <button type="button" className="btn btn-outline btn-sm" onClick={() => void loadAll()} disabled={loading}>
            {loading ? 'Refreshing...' : 'Refresh'}
          </button>
        </div>

        {error && <ErrorBanner message={error} onRetry={() => void loadAll()} />}
        {notice && <div className="alert alert-success">{notice}</div>}

        {tab === 'overview' && (
          <div style={{ display: 'grid', gap: 14 }}>
            <div className="kpi-grid">
              <KpiCard label="Pending Sellers" value={overview?.sellers_pending ?? 0} tone="hold" hint={`${overview?.sellers_approved ?? 0} approved`} />
              <KpiCard label="Pending Medicines" value={overview?.medicines_pending ?? 0} tone="hold" hint={`${overview?.medicines_approved ?? 0} approved`} />
              <KpiCard label="Pending Credentials" value={overview?.credentials_pending ?? 0} tone="hold" hint="Dual-control queue" />
              <KpiCard label="Pending Consults" value={overview?.consultations_pending ?? 0} />
              <KpiCard label="Total Payable (+)" value={formatInr(overview?.total_payable_paise ?? 0)} tone="pos" />
              <KpiCard label="Total Recoverable (-)" value={formatInr(overview?.total_recoverable_paise ?? 0)} tone="neg" />
              <KpiCard label="Active Payout Holds" value={overview?.payout_holds_active ?? 0} tone="hold" />
              <KpiCard label="Audit Events" value={overview?.audit_events_count ?? 0} />
            </div>
          </div>
        )}

        {tab === 'sellers' && isFullAdmin && (
          <div className="card" style={{ display: 'grid', gap: 14 }}>
            <div className="chip-row">
              {(['all', 'pending', 'approved', 'rejected', 'suspended'] as const).map((key) => (
                <button key={key} type="button" className={`chip ${sellerFilter === key ? 'active' : ''}`} onClick={() => setSellerFilter(key)}>
                  {key.toUpperCase()}
                </button>
              ))}
            </div>
            {sellers.length === 0 ? (
              <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No sellers match this status filter.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Seller</th>
                      <th>Type / Region</th>
                      <th>License</th>
                      <th>Owner</th>
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {sellers.map((s) => (
                      <tr key={s.id}>
                        <td>
                          <strong>{s.name}</strong>
                          <div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{s.specialty}</div>
                          {s.moderation_note && <div style={{ fontSize: 12, color: 'var(--ay-danger)' }}>Note: {s.moderation_note}</div>}
                        </td>
                        <td>{s.seller_type.toUpperCase()} · {s.region}</td>
                        <td className="mono">{s.license_number}</td>
                        <td>{s.owner_name}<div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{s.owner_email}</div></td>
                        <td><StatusPill status={s.approval_status} /></td>
                        <td>
                          <div className="chip-row">
                            <button type="button" className="btn btn-emerald btn-sm" onClick={() => moderateSeller(s, 'approved')}>Approve</button>
                            <button type="button" className="btn btn-outline btn-sm" onClick={() => moderateSeller(s, 'rejected')}>Reject</button>
                            <button type="button" className="btn btn-danger btn-sm" onClick={() => moderateSeller(s, 'suspended')}>Suspend</button>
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

        {tab === 'medicines' && isFullAdmin && (
          <div className="card" style={{ display: 'grid', gap: 14 }}>
            <div className="chip-row">
              {(['all', 'pending', 'approved', 'rejected'] as const).map((key) => (
                <button key={key} type="button" className={`chip ${medFilter === key ? 'active' : ''}`} onClick={() => setMedFilter(key)}>
                  {key.toUpperCase()}
                </button>
              ))}
            </div>
            {medicines.length === 0 ? (
              <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No medicines match this status filter.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Medicine</th>
                      <th>Seller</th>
                      <th>Category / Dosha</th>
                      <th>Price / Stock</th>
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {medicines.map((m) => (
                      <tr key={m.id}>
                        <td>
                          <strong>{m.name}</strong>
                          <div style={{ fontSize: 12, color: 'var(--ay-muted)', maxWidth: 280 }}>{m.description}</div>
                          {m.moderation_note && <div style={{ fontSize: 12, color: 'var(--ay-danger)' }}>Note: {m.moderation_note}</div>}
                        </td>
                        <td>{m.seller_name}<div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{m.seller_region}</div></td>
                        <td>{m.category} / {m.dosha_suitability}</td>
                        <td className="mono">{formatInr(m.price_paise)} · Qty {m.stock_qty}</td>
                        <td><StatusPill status={m.approval_status} /></td>
                        <td>
                          <div className="chip-row">
                            <button type="button" className="btn btn-emerald btn-sm" onClick={() => moderateMedicine(m, 'approved')}>Approve</button>
                            <button type="button" className="btn btn-danger btn-sm" onClick={() => moderateMedicine(m, 'rejected')}>Reject</button>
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

        {tab === 'credentials' && isFullAdmin && (
          <div className="card" style={{ display: 'grid', gap: 12 }}>
            <h2 style={{ margin: 0, fontSize: 17 }}>Vaidhya Credential Review (Dual Control)</h2>
            <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>
              Encrypted registry references are never returned to the browser. An administrator cannot approve evidence they submitted.
            </p>
            {credentials.length === 0 ? (
              <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No Vaidhya profiles registered yet.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Vaidhya</th>
                      <th>Credential Type</th>
                      <th>Status</th>
                      <th>Reviewed</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {credentials.map((row) => {
                      const canReview = row.credential_status === 'pending' && row.submitted_by_user_id !== user.id;
                      return (
                        <tr key={row.seller_id}>
                          <td>
                            <strong>{row.seller_name}</strong>
                            <div style={{ fontSize: 12, color: 'var(--ay-muted)' }}>{row.region}</div>
                            {row.reviewer_note && <div style={{ fontSize: 12, color: 'var(--ay-danger)' }}>Note: {row.reviewer_note}</div>}
                          </td>
                          <td>{row.credential_type ?? 'Not submitted'}</td>
                          <td><StatusPill status={row.credential_status ?? 'none'} label={row.credential_status ? row.credential_status.toUpperCase() : 'UNSUBMITTED'} /></td>
                          <td>{formatDateTime(row.reviewed_at)}</td>
                          <td>
                            <div className="chip-row">
                              <button type="button" className="btn btn-outline btn-sm" onClick={() => setCredSubmitTarget(row)}>Submit Evidence</button>
                              <button type="button" className="btn btn-emerald btn-sm" disabled={!canReview} onClick={() => reviewCredential(row, 'approved')}>Approve</button>
                              <button type="button" className="btn btn-danger btn-sm" disabled={!canReview} onClick={() => reviewCredential(row, 'rejected')}>Reject</button>
                            </div>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}

        {tab === 'balances' && (
          <AdminBalancesPage
            report={balances}
            token={token}
            onUnauthorized={clearSession}
            onRefresh={loadAll}
            onNotify={setNotice}
            onError={setError}
          />
        )}

        {tab === 'audit' && (
          <div className="card" style={{ display: 'grid', gap: 12 }}>
            <h2 style={{ margin: 0, fontSize: 17 }}>Immutable Audit Log</h2>
            {auditLogs.length === 0 ? (
              <p style={{ margin: 0, fontSize: 13, color: 'var(--ay-muted)' }}>No governance or finance events recorded yet.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Timestamp</th>
                      <th>Actor</th>
                      <th>Action</th>
                      <th>Target</th>
                      <th>Reason</th>
                    </tr>
                  </thead>
                  <tbody>
                    {auditLogs.map((log) => (
                      <tr key={log.id}>
                        <td>{formatDateTime(log.created_at)}</td>
                        <td>
                          <strong>{log.actor_name ?? `User #${log.actor_user_id ?? '—'}`}</strong>
                          <div style={{ fontSize: 11, color: 'var(--ay-muted)' }}>{log.actor_role}</div>
                        </td>
                        <td className="mono">{log.action}</td>
                        <td className="mono">{log.target_type} #{log.target_id}</td>
                        <td>{log.reason_note ?? '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}
      </section>

      {modModal && (
        <ModerationNoteModal
          title={modModal.title}
          subtitle={modModal.subtitle}
          requireNote={modModal.requireNote}
          confirmLabel={modModal.confirmLabel}
          confirmTone={modModal.tone}
          onClose={() => setModModal(null)}
          onConfirm={modModal.onConfirm}
        />
      )}
      {credSubmitTarget && (
        <CredentialSubmitModal
          sellerName={credSubmitTarget.seller_name}
          onClose={() => setCredSubmitTarget(null)}
          onSubmit={async (payload) => {
            await apiRequest(`/api/v1/admin/vaidhyas/${credSubmitTarget.seller_id}/credential`, {
              method: 'PUT',
              token,
              body: payload,
              onUnauthorized: clearSession,
            });
            setNotice(`Submitted credential evidence for ${credSubmitTarget.seller_name} (pending second-admin review).`);
            await loadAll();
          }}
        />
      )}
    </div>
  );
}
