export type PortalRole = 'seller' | 'admin' | 'finance_admin' | 'super_admin';

export interface PortalUser {
  id: number;
  name: string;
  email: string;
  role: PortalRole;
}

export interface PaginatedResponse<T> {
  data: T[];
  current_page: number;
  last_page: number;
  total: number;
}

export interface SellerClinic {
  id: number;
  name: string;
  seller_type: 'vaidhya' | 'organization' | 'manufacturer';
  specialty: string;
  region: string;
  license_number: string;
  bio: string | null;
  consultation_languages: string[];
  approval_status: 'pending' | 'approved' | 'rejected' | 'suspended';
  moderation_note: string | null;
  payout_hold: boolean;
  payout_hold_reason: string | null;
  bank_last4?: string | null;
  is_demo?: boolean;
  owner_name?: string;
  owner_email?: string;
  updated_at?: string;
}

export interface MedicineRow {
  id: number;
  seller_id: number;
  seller_name?: string;
  seller_region?: string;
  name: string;
  brand_name: string | null;
  category: 'churna' | 'rasayana' | 'taila' | 'kwatha' | 'vati' | 'asava';
  dosha_suitability: 'vata' | 'pitta' | 'kapha' | 'tridosha';
  description: string;
  symptoms: string | null;
  diseases: string | null;
  usage_instructions: string | null;
  ingredients?: string | null;
  dosage?: string | null;
  price_paise: number;
  stock_qty: number;
  unit_label: string;
  approval_status: 'pending' | 'approved' | 'rejected';
  seller_approval_status: 'pending' | 'approved' | 'rejected' | 'suspended';
  moderation_note: string | null;
  updated_at?: string;
}

export interface ConsultationRequestRow {
  id: number;
  vaidhya_id: number;
  vaidhya_name: string;
  full_name: string;
  phone: string;
  preferred_language: string;
  preferred_time: string;
  consent: boolean | number;
  consented_at: string | null;
  status: 'pending' | 'accepted' | 'declined' | 'cancelled';
  created_at: string;
}

export interface SellerFinanceSummary {
  currency: string;
  gross_sales_paise: number;
  fees_paise: number;
  refunds_paise: number;
  payouts_paise: number;
  current_balance_paise: number;
  balance_status: 'transfer_due' | 'recovery_due' | 'settled';
  payout_hold: boolean;
}

export interface LedgerEntryRow {
  id: number;
  seller_id: number;
  order_id: number | null;
  payout_id: number | null;
  entry_type: string;
  amount_paise: number;
  currency: string;
  balance_after_paise: number;
  reason_note: string;
  idempotency_key: string;
  created_at: string;
}

export interface PayoutRow {
  id: number;
  seller_id: number;
  direction: 'payout_to_seller' | 'recovery_from_seller';
  amount_paise: number;
  method: string;
  utr_reference: string | null;
  status: string;
  reason_note: string;
  settled_at: string | null;
  created_at: string;
}

export interface AdminOverview {
  sellers_pending: number;
  sellers_approved: number;
  medicines_pending: number;
  medicines_approved: number;
  credentials_pending: number;
  consultations_pending: number;
  payout_holds_active: number;
  total_payable_paise: number;
  total_recoverable_paise: number;
  audit_events_count: number;
}

export interface AdminBalanceRow {
  id: number;
  name: string;
  region: string;
  approval_status: string;
  payout_hold: boolean;
  payout_hold_reason: string | null;
  balance_paise: number;
  balance_status: 'transfer_due' | 'recovery_due' | 'on_hold' | 'settled';
}

export interface AdminBalanceReport {
  kpis: {
    total_payable_paise: number;
    total_recoverable_paise: number;
    on_hold_count: number;
    settled_count: number;
  };
  rows: AdminBalanceRow[];
}

export interface CredentialRow {
  seller_id: number;
  seller_name: string;
  region: string;
  seller_approval_status: string;
  is_demo: boolean | number;
  credential_type: string | null;
  credential_status: 'pending' | 'approved' | 'rejected' | null;
  submitted_by_user_id: number | null;
  reviewed_by_user_id: number | null;
  reviewed_at: string | null;
  reviewer_note: string | null;
}

export interface AuditLogRow {
  id: number;
  actor_user_id: number | null;
  actor_name: string | null;
  actor_email: string | null;
  actor_role: string;
  action: string;
  target_type: string;
  target_id: number;
  before_json: string | null;
  after_json: string | null;
  reason_note: string | null;
  created_at: string;
}
