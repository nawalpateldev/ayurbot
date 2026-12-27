import React, { useMemo, useState } from 'react';
import { ErrorBanner, Modal } from '../../components/PortalUi';
import { evaluateDmraFields } from '../../lib/dmra';
import type { MedicineRow, SellerClinic } from '../../lib/types';

export function ClinicFormModal({
  existing,
  onClose,
  onSave,
}: {
  existing: SellerClinic | null;
  onClose: () => void;
  onSave: (payload: {
    name: string;
    seller_type?: SellerClinic['seller_type'];
    specialty: string;
    region: string;
    license_number: string;
    bio: string;
    consultation_languages: string[];
  }) => Promise<void>;
}) {
  const [name, setName] = useState(existing?.name ?? '');
  const [sellerType, setSellerType] = useState<SellerClinic['seller_type']>(existing?.seller_type ?? 'vaidhya');
  const [specialty, setSpecialty] = useState(existing?.specialty ?? '');
  const [region, setRegion] = useState(existing?.region ?? '');
  const [license, setLicense] = useState(existing?.license_number ?? '');
  const [bio, setBio] = useState(existing?.bio ?? '');
  const [languages, setLanguages] = useState((existing?.consultation_languages ?? ['English', 'Hindi']).join(', '));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSaving(true);
    try {
      const langs = languages
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean)
        .slice(0, 6);
      await onSave({
        name: name.trim(),
        ...(existing ? {} : { seller_type: sellerType }),
        specialty: specialty.trim(),
        region: region.trim(),
        license_number: license.trim(),
        bio: bio.trim(),
        consultation_languages: langs,
      });
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save clinic.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      title={existing ? 'Edit Clinic / Storefront' : 'Register Clinic / Seller'}
      subtitle="Changes return to the Admin moderation queue before appearing publicly."
      onClose={onClose}
    >
      <form onSubmit={submit} className="form-grid">
        {error && <ErrorBanner message={error} />}
        <div className="field">
          <label>Clinic / Brand Name *</label>
          <input required minLength={2} maxLength={120} value={name} onChange={(e) => setName(e.target.value)} />
        </div>
        {!existing && (
          <div className="field">
            <label>Seller Type *</label>
            <select value={sellerType} onChange={(e) => setSellerType(e.target.value as SellerClinic['seller_type'])}>
              <option value="vaidhya">Vaidhya / Practitioner</option>
              <option value="organization">Ayurvedic Clinic / Organization</option>
              <option value="manufacturer">GMP Manufacturer</option>
            </select>
          </div>
        )}
        <div className="form-row">
          <div className="field">
            <label>Specialty *</label>
            <input required minLength={2} maxLength={120} value={specialty} onChange={(e) => setSpecialty(e.target.value)} placeholder="e.g. Rasayana & Panchakarma" />
          </div>
          <div className="field">
            <label>Region (City, State) *</label>
            <input required minLength={2} maxLength={80} value={region} onChange={(e) => setRegion(e.target.value)} placeholder="e.g. Thrissur, Kerala" />
          </div>
        </div>
        <div className="form-row">
          <div className="field">
            <label>AYUSH / License Number *</label>
            <input required minLength={2} maxLength={60} value={license} onChange={(e) => setLicense(e.target.value)} />
          </div>
          <div className="field">
            <label>Consultation Languages</label>
            <input value={languages} onChange={(e) => setLanguages(e.target.value)} placeholder="English, Hindi" />
          </div>
        </div>
        <div className="field">
          <label>Short Bio</label>
          <textarea rows={3} maxLength={1000} value={bio} onChange={(e) => setBio(e.target.value)} />
        </div>
        <div className="modal-actions">
          <button type="button" className="btn btn-outline" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn btn-primary" disabled={saving}>
            {saving ? 'Submitting...' : 'Submit for Admin Review'}
          </button>
        </div>
      </form>
    </Modal>
  );
}

export function MedicineFormModal({
  clinics,
  existing,
  onClose,
  onSave,
}: {
  clinics: SellerClinic[];
  existing: MedicineRow | null;
  onClose: () => void;
  onSave: (payload: Record<string, unknown>) => Promise<void>;
}) {
  const [sellerId, setSellerId] = useState<number>(existing?.seller_id ?? clinics[0]?.id ?? 0);
  const [name, setName] = useState(existing?.name ?? '');
  const [brandName, setBrandName] = useState(existing?.brand_name ?? '');
  const [category, setCategory] = useState<MedicineRow['category']>(existing?.category ?? 'churna');
  const [dosha, setDosha] = useState<MedicineRow['dosha_suitability']>(existing?.dosha_suitability ?? 'tridosha');
  const [priceRupees, setPriceRupees] = useState(existing ? (existing.price_paise / 100).toFixed(2) : '');
  const [stockQty, setStockQty] = useState(existing ? String(existing.stock_qty) : '20');
  const [unitLabel, setUnitLabel] = useState(existing?.unit_label ?? '100g Jar');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [symptoms, setSymptoms] = useState(existing?.symptoms ?? '');
  const [diseases, setDiseases] = useState(existing?.diseases ?? '');
  const [usage, setUsage] = useState(existing?.usage_instructions ?? '');
  const [ingredients, setIngredients] = useState(existing?.ingredients ?? '');
  const [dosage, setDosage] = useState(existing?.dosage ?? '');
  const [acceptedDisclaimer, setAcceptedDisclaimer] = useState(Boolean(existing));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const dmra = useMemo(
    () => evaluateDmraFields([name, description, symptoms, diseases, usage]),
    [name, description, symptoms, diseases, usage]
  );

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const pricePaise = Math.round(Number(priceRupees) * 100);
    const stock = Number.parseInt(stockQty, 10);
    if (!Number.isFinite(pricePaise) || pricePaise < 100) {
      setError('Enter a valid price of at least ₹1.00.');
      return;
    }
    if (!Number.isInteger(stock) || stock < 0) {
      setError('Enter a valid stock quantity (0 or more).');
      return;
    }
    if (dmra.hasBlocking) {
      setError('Fix the blocked DMRA 1954 phrases before submitting.');
      return;
    }
    if (!acceptedDisclaimer) {
      setError('Please confirm the DMRA 1954 compliance declaration.');
      return;
    }

    setSaving(true);
    try {
      await onSave({
        ...(existing ? {} : { seller_id: sellerId }),
        name: name.trim(),
        brand_name: brandName.trim() || null,
        category,
        dosha_suitability: dosha,
        description: description.trim(),
        symptoms: symptoms.trim() || null,
        diseases: diseases.trim() || null,
        usage_instructions: usage.trim() || null,
        ingredients: ingredients.trim() || null,
        dosage: dosage.trim() || null,
        price_paise: pricePaise,
        stock_qty: stock,
        unit_label: unitLabel.trim(),
      });
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save medicine.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      title={existing ? 'Edit Medicine Listing' : 'Add Ayurvedic Medicine'}
      subtitle="Live DMRA 1954 screening prevents prohibited disease-cure claims before Admin review."
      onClose={onClose}
    >
      <form onSubmit={submit} className="form-grid">
        {error && <ErrorBanner message={error} />}
        {!existing && (
          <div className="field">
            <label>Clinic / Seller *</label>
            <select value={sellerId} onChange={(e) => setSellerId(Number(e.target.value))}>
              {clinics.map((c) => (
                <option key={c.id} value={c.id}>{c.name} ({c.approval_status})</option>
              ))}
            </select>
          </div>
        )}
        <div className="form-row">
          <div className="field">
            <label>Medicine Name *</label>
            <input required minLength={2} maxLength={120} value={name} onChange={(e) => setName(e.target.value)} />
          </div>
          <div className="field">
            <label>Brand Name</label>
            <input maxLength={120} value={brandName} onChange={(e) => setBrandName(e.target.value)} />
          </div>
        </div>
        <div className="form-row">
          <div className="field">
            <label>Category *</label>
            <select value={category} onChange={(e) => setCategory(e.target.value as MedicineRow['category'])}>
              <option value="churna">Churna</option>
              <option value="rasayana">Rasayana</option>
              <option value="taila">Taila</option>
              <option value="kwatha">Kwatha</option>
              <option value="vati">Vati</option>
              <option value="asava">Asava</option>
            </select>
          </div>
          <div className="field">
            <label>Dosha Suitability *</label>
            <select value={dosha} onChange={(e) => setDosha(e.target.value as MedicineRow['dosha_suitability'])}>
              <option value="tridosha">Tridosha</option>
              <option value="vata">Vata</option>
              <option value="pitta">Pitta</option>
              <option value="kapha">Kapha</option>
            </select>
          </div>
        </div>
        <div className="form-row">
          <div className="field">
            <label>Price (INR) *</label>
            <input required type="number" step="0.01" min="1" value={priceRupees} onChange={(e) => setPriceRupees(e.target.value)} />
          </div>
          <div className="field">
            <label>Stock Qty *</label>
            <input required type="number" min="0" value={stockQty} onChange={(e) => setStockQty(e.target.value)} />
          </div>
          <div className="field">
            <label>Pack Size *</label>
            <input required maxLength={40} value={unitLabel} onChange={(e) => setUnitLabel(e.target.value)} />
          </div>
        </div>
        <div className="field">
          <label>Description *</label>
          <textarea required minLength={5} rows={3} value={description} onChange={(e) => setDescription(e.target.value)} />
        </div>
        <div className="form-row">
          <div className="field">
            <label>Symptoms Supported</label>
            <input value={symptoms} onChange={(e) => setSymptoms(e.target.value)} />
          </div>
          <div className="field">
            <label>Wellness Categories</label>
            <input value={diseases} onChange={(e) => setDiseases(e.target.value)} />
          </div>
        </div>
        <div className="field">
          <label>Usage Instructions</label>
          <input value={usage} onChange={(e) => setUsage(e.target.value)} />
        </div>
        <div className="form-row">
          <div className="field">
            <label>Key Ingredients</label>
            <input maxLength={300} value={ingredients} onChange={(e) => setIngredients(e.target.value)} />
          </div>
          <div className="field">
            <label>Suggested Dosage</label>
            <input maxLength={200} value={dosage} onChange={(e) => setDosage(e.target.value)} />
          </div>
        </div>

        <div className={`alert ${dmra.hasBlocking ? 'alert-error' : dmra.issues.length ? 'alert-warn' : 'alert-success'}`}>
          <strong>DMRA 1954 Screening: {dmra.hasBlocking ? 'Blocked' : dmra.issues.length ? 'Advisory Warnings' : 'Clear'}</strong>
          {dmra.issues.length === 0 ? (
            <div style={{ marginTop: 4 }}>No prohibited cure claims detected.</div>
          ) : (
            <ul style={{ margin: '6px 0 0', paddingLeft: 18 }}>
              {dmra.issues.map((issue, idx) => (
                <li key={`${issue.label}-${idx}`}>
                  <strong>{issue.severity.toUpperCase()}:</strong> "{issue.term}" — {issue.suggestion}
                </li>
              ))}
            </ul>
          )}
        </div>

        <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 13 }}>
          <input
            type="checkbox"
            checked={acceptedDisclaimer}
            onChange={(e) => setAcceptedDisclaimer(e.target.checked)}
            style={{ width: 'auto' }}
          />
          I confirm this listing follows traditional wellness framing under DMRA 1954 and Ayush guidelines.
        </label>

        <div className="modal-actions">
          <button type="button" className="btn btn-outline" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn btn-primary" disabled={saving || dmra.hasBlocking}>
            {saving ? 'Submitting...' : 'Submit for Review'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
