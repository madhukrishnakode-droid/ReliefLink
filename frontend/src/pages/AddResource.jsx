import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import PartnerLayout from '../layouts/PartnerLayout';
import { offerApi } from '../api/offerApi';
import { extractApiError } from '../api/axiosConfig';
import { RESOURCE_CATEGORIES, UNIT_SUGGESTIONS } from '../utils/constants';

function toLocalDateTimeInput(date) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function initialForm() {
  const now = new Date();
  const nextWeek = new Date(now.getTime() + 7 * 24 * 60 * 60 * 1000);
  return {
    category: 'FOOD',
    title: '',
    description: '',
    quantity: '',
    unit: 'kg',
    area: '',
    availableFrom: toLocalDateTimeInput(now),
    availableUntil: toLocalDateTimeInput(nextWeek)
  };
}

export default function AddResource() {
  const navigate = useNavigate();
  const [form, setForm] = useState(initialForm);
  const [fieldErrors, setFieldErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const nowInput = toLocalDateTimeInput(new Date());

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: '' }));
  };

  const validateClient = () => {
    const errors = {};
    if (!form.quantity || Number(form.quantity) <= 0) errors.quantity = 'Quantity must be greater than zero.';
    if (!form.unit.trim()) errors.unit = 'Unit is required.';
    if (!form.area.trim()) errors.area = 'Availability area is required.';
    if (!form.availableFrom) errors.availableFrom = 'Start date/time is required.';
    if (!form.availableUntil) errors.availableUntil = 'End date/time is required.';

    const fromDate = form.availableFrom ? new Date(form.availableFrom) : null;
    const untilDate = form.availableUntil ? new Date(form.availableUntil) : null;
    const current = new Date();

    if (fromDate && untilDate && untilDate <= fromDate) {
      errors.availableUntil = 'Available Until must be after Available From.';
    } else if (untilDate && untilDate <= current) {
      errors.availableUntil = `Available Until must be in the future (your current system date is ${current.toLocaleDateString()}).`;
    }
    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setApiError('');
    const errors = validateClient();
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        ...form,
        quantity: Number(form.quantity),
        availableFrom: form.availableFrom.length === 16 ? `${form.availableFrom}:00` : form.availableFrom,
        availableUntil: form.availableUntil.length === 16 ? `${form.availableUntil}:00` : form.availableUntil
      };
      const created = await offerApi.createOffer(payload);
      navigate(`/partner/resources/${created.id}`);
    } catch (err) {
      const parsed = extractApiError(err, 'Failed to publish resource offer');
      setApiError(parsed.message);
      setFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <PartnerLayout>
      <div style={{ maxWidth: 740, margin: '0 auto' }}>
        <div className="page-header">
          <div>
            <h1 className="page-title">Publish Resource Offer</h1>
            <p className="page-subtitle">
              Only verified organizations can publish supplies. You can also donate directly to active disaster requests.
            </p>
          </div>
        </div>

        {apiError && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{apiError}</div>}

        <div className="card">
          <form onSubmit={handleSubmit}>
            <div className="grid grid-2">
              <div className="form-group">
                <label className="form-label">Resource Category *</label>
                <select name="category" className="form-control" value={form.category} onChange={handleChange}>
                  {RESOURCE_CATEGORIES.map((cat) => (
                    <option key={cat} value={cat}>{cat.replace(/_/g, ' ')}</option>
                  ))}
                </select>
                {fieldErrors.category && <span className="field-error">{fieldErrors.category}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Resource Name / Title (Optional)</label>
                <input name="title" className="form-control" value={form.title} onChange={handleChange} placeholder="e.g. Dry Ration Rice Packs" />
                {fieldErrors.title && <span className="field-error">{fieldErrors.title}</span>}
              </div>
            </div>

            <div className="form-group">
              <label className="form-label">Description (Optional)</label>
              <textarea name="description" rows="2" className="form-control" value={form.description} onChange={handleChange} placeholder="Packaging details, storage notes, or pickup timing" />
              {fieldErrors.description && <span className="field-error">{fieldErrors.description}</span>}
            </div>

            <div className="grid grid-3">
              <div className="form-group">
                <label className="form-label">Total Quantity *</label>
                <input type="number" step="0.01" min="0.01" name="quantity" className={`form-control ${fieldErrors.quantity ? 'error' : ''}`} value={form.quantity} onChange={handleChange} placeholder="100" />
                {fieldErrors.quantity && <span className="field-error">{fieldErrors.quantity}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Unit *</label>
                <input list="unit-options" name="unit" className={`form-control ${fieldErrors.unit ? 'error' : ''}`} value={form.unit} onChange={handleChange} placeholder="kg, litres, kits..." />
                <datalist id="unit-options">
                  {UNIT_SUGGESTIONS.map((u) => <option key={u} value={u} />)}
                </datalist>
                {fieldErrors.unit && <span className="field-error">{fieldErrors.unit}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Availability Area *</label>
                <input name="area" className={`form-control ${fieldErrors.area ? 'error' : ''}`} value={form.area} onChange={handleChange} placeholder="e.g. North Zone" />
                {fieldErrors.area && <span className="field-error">{fieldErrors.area}</span>}
              </div>
            </div>

            <div className="grid grid-2">
              <div className="form-group">
                <label className="form-label">Available From *</label>
                <input
                  type="datetime-local"
                  name="availableFrom"
                  className={`form-control ${fieldErrors.availableFrom ? 'error' : ''}`}
                  value={form.availableFrom}
                  onChange={handleChange}
                />
                {fieldErrors.availableFrom && <span className="field-error">{fieldErrors.availableFrom}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Available Until *</label>
                <input
                  type="datetime-local"
                  name="availableUntil"
                  min={form.availableFrom || nowInput}
                  className={`form-control ${fieldErrors.availableUntil ? 'error' : ''}`}
                  value={form.availableUntil}
                  onChange={handleChange}
                />
                <span className="form-hint">Must be after start time and current system date ({new Date().toLocaleDateString()}).</span>
                {fieldErrors.availableUntil && <span className="field-error">{fieldErrors.availableUntil}</span>}
              </div>
            </div>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.65rem', marginTop: '0.5rem' }}>
              <button type="button" className="btn btn-outline" onClick={() => navigate('/partner/resources')}>
                Cancel
              </button>
              <button type="button" className="btn btn-outline" onClick={() => { setForm(initialForm()); setFieldErrors({}); setApiError(''); }}>
                Reset
              </button>
              <button type="submit" className="btn btn-primary" disabled={submitting}>
                {submitting ? 'Publishing...' : 'Publish Offer'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </PartnerLayout>
  );
}
