import { useEffect, useState } from 'react';
import { getOrganizations } from '../../api/partnerApi';
import { getVolunteers } from '../../api/volunteerApi';
import { MEASUREMENT_UNITS, RESOURCE_CATEGORIES } from '../../utils/constants';

export default function ReportFilters({
  config = {},
  initialValues = {},
  onApply,
  onReset
}) {
  const [draft, setDraft] = useState({
    from: initialValues.from || '',
    to: initialValues.to || '',
    category: initialValues.category || '',
    area: initialValues.area || '',
    status: initialValues.status || '',
    verificationStatus: initialValues.verificationStatus || '',
    verificationMethod: initialValues.verificationMethod || '',
    partnerId: initialValues.partnerId || '',
    volunteerId: initialValues.volunteerId || '',
    urgency: initialValues.urgency || '',
    unit: initialValues.unit || '',
    mode: initialValues.mode || 'COHORT',
    grouping: initialValues.grouping || 'DAILY'
  });
  const [dateError, setDateError] = useState('');
  const [partners, setPartners] = useState([]);
  const [volunteers, setVolunteers] = useState([]);

  useEffect(() => {
    setDraft((prev) => ({ ...prev, ...initialValues }));
  }, [initialValues]);

  useEffect(() => {
    let active = true;
    if (config.showPartner) {
      getOrganizations({ size: 100 })
        .then((res) => {
          if (active) {
            setPartners(res?.content || []);
          }
        })
        .catch(() => {
          if (active) {
            setPartners([]);
          }
        });
    }
    if (config.showVolunteer) {
      getVolunteers({ size: 100 })
        .then((res) => {
          if (active) {
            setVolunteers(res?.content || []);
          }
        })
        .catch(() => {
          if (active) {
            setVolunteers([]);
          }
        });
    }
    return () => {
      active = false;
    };
  }, [config.showPartner, config.showVolunteer]);

  const handleChange = (field) => (event) => {
    setDateError('');
    const value = event.target.value;
    setDraft((prev) => ({ ...prev, [field]: value }));
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    if (draft.from && draft.to && draft.from > draft.to) {
      setDateError('From date cannot be later than To date.');
      return;
    }
    setDateError('');
    onApply(draft);
  };

  const handleReset = () => {
    const empty = {
      from: '',
      to: '',
      category: '',
      area: '',
      status: '',
      verificationStatus: '',
      verificationMethod: '',
      partnerId: '',
      volunteerId: '',
      urgency: '',
      unit: '',
      mode: config.defaultMode || 'COHORT',
      grouping: config.defaultGrouping || 'DAILY'
    };
    setDateError('');
    setDraft(empty);
    onReset(empty);
  };

  return (
    <form className="card shadow-sm mb-4" onSubmit={handleSubmit}>
      <div className="card-body p-3">
        <div className="row g-2 align-items-end">
          <div className="col-6 col-md-2">
            <label htmlFor="report-filter-from" className="form-label small mb-1">
              From Date
            </label>
            <input
              id="report-filter-from"
              type="date"
              className="form-control form-control-sm"
              value={draft.from}
              onChange={handleChange('from')}
            />
          </div>
          <div className="col-6 col-md-2">
            <label htmlFor="report-filter-to" className="form-label small mb-1">
              To Date
            </label>
            <input
              id="report-filter-to"
              type="date"
              className="form-control form-control-sm"
              value={draft.to}
              onChange={handleChange('to')}
            />
          </div>
          {config.showCategory !== false ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-category" className="form-label small mb-1">
                Category
              </label>
              <select
                id="report-filter-category"
                className="form-select form-select-sm"
                value={draft.category}
                onChange={handleChange('category')}
              >
                <option value="">All Categories</option>
                {RESOURCE_CATEGORIES.map((c) => (
                  <option key={c} value={c}>
                    {c}
                  </option>
                ))}
              </select>
            </div>
          ) : null}
          {config.showUnit ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-unit" className="form-label small mb-1">
                Unit
              </label>
              <select
                id="report-filter-unit"
                className="form-select form-select-sm"
                value={draft.unit}
                onChange={handleChange('unit')}
              >
                <option value="">All Units</option>
                {MEASUREMENT_UNITS.map((u) => (
                  <option key={u} value={u}>
                    {u}
                  </option>
                ))}
              </select>
            </div>
          ) : null}
          {config.showArea !== false ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-area" className="form-label small mb-1">
                Service Area
              </label>
              <input
                id="report-filter-area"
                type="text"
                className="form-control form-control-sm"
                placeholder="Approximate area"
                value={draft.area}
                onChange={handleChange('area')}
              />
            </div>
          ) : null}
          {config.statusOptions ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-status" className="form-label small mb-1">
                Status
              </label>
              <select
                id="report-filter-status"
                className="form-select form-select-sm"
                value={draft.status}
                onChange={handleChange('status')}
              >
                <option value="">All Statuses</option>
                {config.statusOptions.map((st) => (
                  <option key={st} value={st}>
                    {st}
                  </option>
                ))}
              </select>
            </div>
          ) : null}
          {config.showVerificationStatus ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-verif" className="form-label small mb-1">
                Verification
              </label>
              <select
                id="report-filter-verif"
                className="form-select form-select-sm"
                value={draft.verificationStatus}
                onChange={handleChange('verificationStatus')}
              >
                <option value="">All</option>
                <option value="PENDING">PENDING</option>
                <option value="UNDER_REVIEW">UNDER_REVIEW</option>
                <option value="VERIFIED">VERIFIED</option>
                <option value="REJECTED">REJECTED</option>
              </select>
            </div>
          ) : null}
          {config.showPartner ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-partner" className="form-label small mb-1">
                Partner Organization
              </label>
              <select
                id="report-filter-partner"
                className="form-select form-select-sm"
                value={draft.partnerId}
                onChange={handleChange('partnerId')}
              >
                <option value="">All Partners</option>
                {partners.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>
          ) : null}
          {config.showVolunteer ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-volunteer" className="form-label small mb-1">
                Volunteer
              </label>
              <select
                id="report-filter-volunteer"
                className="form-select form-select-sm"
                value={draft.volunteerId}
                onChange={handleChange('volunteerId')}
              >
                <option value="">All Volunteers</option>
                {volunteers.map((v) => (
                  <option key={v.id} value={v.id}>
                    {v.name}
                  </option>
                ))}
              </select>
            </div>
          ) : null}
          {config.showMode ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-mode" className="form-label small mb-1">
                Date Mode
              </label>
              <select
                id="report-filter-mode"
                className="form-select form-select-sm"
                value={draft.mode}
                onChange={handleChange('mode')}
              >
                <option value="COHORT">Need Cohort</option>
                <option value="VERIFICATION_ACTIVITY">Verification Activity</option>
              </select>
            </div>
          ) : null}
          {config.showGrouping ? (
            <div className="col-6 col-md-2">
              <label htmlFor="report-filter-grouping" className="form-label small mb-1">
                Trend Grouping
              </label>
              <select
                id="report-filter-grouping"
                className="form-select form-select-sm"
                value={draft.grouping}
                onChange={handleChange('grouping')}
              >
                <option value="DAILY">DAILY</option>
                <option value="WEEKLY">WEEKLY</option>
                <option value="MONTHLY">MONTHLY</option>
              </select>
            </div>
          ) : null}
          <div className="col-12 col-md-auto d-flex gap-2 ms-auto">
            <button type="submit" className="btn btn-primary btn-sm">
              Apply Filters
            </button>
            <button type="button" className="btn btn-outline-secondary btn-sm" onClick={handleReset}>
              Reset Filters
            </button>
          </div>
        </div>
        {dateError ? (
          <div className="text-danger small mt-2" role="alert">
            {dateError}
          </div>
        ) : null}
      </div>
    </form>
  );
}
