import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { createDispatch, getEligibleAllocations } from '../../../api/dispatchApi';
import { getVolunteerById, getVolunteers } from '../../../api/volunteerApi';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? String(value) : date.toLocaleString();
}

function normalizeDateTimeInput(value) {
  if (!value) {
    return value;
  }
  return value.length === 16 ? `${value}:00` : value;
}

export default function CoordinatorDispatchCreate() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const preselectedAllocId = searchParams.get('allocationId') || '';

  const [allocations, setAllocations] = useState([]);
  const [volunteers, setVolunteers] = useState([]);
  const [volunteerDetail, setVolunteerDetail] = useState(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [apiError, setApiError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});

  const [form, setForm] = useState({
    allocationId: preselectedAllocId,
    volunteerId: '',
    plannedPickupAt: '',
    plannedDeliveryAt: '',
    remarks: ''
  });

  useEffect(() => {
    let active = true;
    setLoading(true);
    Promise.all([getEligibleAllocations({ size: 50 }), getVolunteers({ size: 50 })])
      .then(([allocRes, volRes]) => {
        if (!active) return;
        setAllocations(allocRes?.content || []);
        setVolunteers(volRes?.content || []);
      })
      .catch((error) => {
        if (!active) return;
        setApiError(error?.response?.data?.message || 'Unable to load eligible allocations or volunteers.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!form.volunteerId) {
      setVolunteerDetail(null);
      return;
    }
    let active = true;
    getVolunteerById(form.volunteerId)
      .then((res) => {
        if (active) setVolunteerDetail(res);
      })
      .catch(() => {
        if (active) setVolunteerDetail(null);
      });
    return () => {
      active = false;
    };
  }, [form.volunteerId]);

  const selectedAllocation = allocations.find((a) => String(a.allocationId) === String(form.allocationId));

  const validate = () => {
    const errors = {};
    if (!form.allocationId) {
      errors.allocationId = 'Please select an eligible resource allocation.';
    }
    if (!form.volunteerId) {
      errors.volunteerId = 'Please select a volunteer.';
    }
    if (!form.plannedPickupAt) {
      errors.plannedPickupAt = 'Planned pickup date and time is required.';
    } else if (new Date(form.plannedPickupAt) < new Date()) {
      errors.plannedPickupAt = 'Planned pickup time cannot be in the past.';
    }
    if (!form.plannedDeliveryAt) {
      errors.plannedDeliveryAt = 'Planned delivery date and time is required.';
    } else if (form.plannedPickupAt && new Date(form.plannedDeliveryAt) < new Date(form.plannedPickupAt)) {
      errors.plannedDeliveryAt = 'Planned delivery cannot be earlier than planned pickup.';
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (submitting || !validate()) {
      return;
    }
    setSubmitting(true);
    setApiError('');
    try {
      const created = await createDispatch({
        allocationId: Number(form.allocationId),
        volunteerId: Number(form.volunteerId),
        plannedPickupAt: normalizeDateTimeInput(form.plannedPickupAt),
        plannedDeliveryAt: normalizeDateTimeInput(form.plannedDeliveryAt),
        remarks: form.remarks.trim() || null
      });
      navigate(`/coordinator/dispatch/${created.id}`, {
        replace: true,
        state: {
          message: `Dispatch #${created.id} created and assigned to ${created.volunteerName}.`
        }
      });
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to create dispatch task.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="row justify-content-center">
      <div className="col-lg-9">
        <div className="mb-3">
          <Link className="btn btn-outline-secondary btn-sm" to="/coordinator/dispatch">
            &larr; Back to Dispatch Management
          </Link>
        </div>

        <div className="alert alert-warning small" role="note">
          <strong>Non-Emergency Coordination Notice:</strong> Dispatch tasks schedule humanitarian resource transfers
          only. Immediate life or safety emergencies must be directed to official emergency services.
        </div>

        <div className="card shadow-sm">
          <div className="card-body p-4">
            <h1 className="h4 mb-1">Create Dispatch Task</h1>
            <p className="text-muted small mb-4">
              Assign a volunteer and schedule pickup and delivery for a reserved allocation.
            </p>

            {apiError && (
              <div className="alert alert-danger" role="alert">
                {apiError}
              </div>
            )}

            {loading ? (
              <div className="d-flex justify-content-center py-4">
                <div className="spinner-border text-primary" role="status">
                  <span className="visually-hidden">Loading dispatch options...</span>
                </div>
              </div>
            ) : (
              <form onSubmit={handleSubmit} noValidate>
                <div className="mb-3">
                  <label htmlFor="dispatch-allocation" className="form-label">
                    Eligible Resource Allocation
                  </label>
                  <select
                    id="dispatch-allocation"
                    className={`form-select ${fieldErrors.allocationId ? 'is-invalid' : ''}`}
                    value={form.allocationId}
                    onChange={(e) => {
                      setForm((prev) => ({ ...prev, allocationId: e.target.value }));
                      setFieldErrors((prev) => ({ ...prev, allocationId: '' }));
                    }}
                    disabled={submitting}
                  >
                    <option value="">-- Select Reserved Allocation --</option>
                    {allocations.map((a) => (
                      <option key={a.allocationId} value={a.allocationId}>
                        Alloc #{a.allocationId} — {a.resourceName} ({a.allocatedQty} {a.unit}) | {a.pickupArea} &rarr;{' '}
                        {a.deliveryArea}
                      </option>
                    ))}
                  </select>
                  {fieldErrors.allocationId && (
                    <div className="invalid-feedback">{fieldErrors.allocationId}</div>
                  )}
                </div>

                {selectedAllocation && (
                  <div className="border rounded p-3 bg-light mb-3 small">
                    <div className="fw-semibold mb-1">
                      Selected Allocation #{selectedAllocation.allocationId}: {selectedAllocation.resourceName} (
                      {selectedAllocation.allocatedQty} {selectedAllocation.unit})
                    </div>
                    <div className="row g-2">
                      <div className="col-md-6">
                        <strong>Partner:</strong> {selectedAllocation.partnerName} ({selectedAllocation.pickupArea})
                      </div>
                      <div className="col-md-6">
                        <strong>Delivery Area:</strong> {selectedAllocation.deliveryArea} (Need #
                        {selectedAllocation.needId} &middot; {selectedAllocation.needUrgency})
                      </div>
                      <div className="col-md-6">
                        <strong>Offer Availability:</strong> {formatDateTime(selectedAllocation.offerAvailableFrom)} to{' '}
                        {formatDateTime(selectedAllocation.offerAvailableUntil)}
                      </div>
                      <div className="col-md-6">
                        <strong>Need Valid Until:</strong> {formatDateTime(selectedAllocation.needValidUntil)}
                      </div>
                    </div>
                  </div>
                )}

                <div className="mb-3">
                  <label htmlFor="dispatch-volunteer" className="form-label">
                    Assigned Volunteer
                  </label>
                  <select
                    id="dispatch-volunteer"
                    className={`form-select ${fieldErrors.volunteerId ? 'is-invalid' : ''}`}
                    value={form.volunteerId}
                    onChange={(e) => {
                      setForm((prev) => ({ ...prev, volunteerId: e.target.value }));
                      setFieldErrors((prev) => ({ ...prev, volunteerId: '' }));
                    }}
                    disabled={submitting}
                  >
                    <option value="">-- Select Registered Volunteer --</option>
                    {volunteers.map((v) => (
                      <option key={v.id} value={v.id}>
                        {v.name} (Active Tasks: {v.activeTaskCount}, Assigned: {v.assignedTaskCount}, Accepted:{' '}
                        {v.acceptedTaskCount})
                      </option>
                    ))}
                  </select>
                  {fieldErrors.volunteerId && (
                    <div className="invalid-feedback">{fieldErrors.volunteerId}</div>
                  )}
                </div>

                {volunteerDetail && (
                  <div className="border rounded p-3 bg-light mb-3 small">
                    <div className="fw-semibold mb-1">
                      Volunteer Workload: {volunteerDetail.name} ({volunteerDetail.activeTaskCount} active tasks)
                    </div>
                    {!volunteerDetail.scheduledCommitments || volunteerDetail.scheduledCommitments.length === 0 ? (
                      <div className="text-muted">No active scheduled commitments.</div>
                    ) : (
                      <ul className="mb-0 ps-3">
                        {volunteerDetail.scheduledCommitments.map((c) => (
                          <li key={c.dispatchId}>
                            Task #{c.dispatchId} ({c.status}): {c.resourceName} — {formatDateTime(c.plannedPickupAt)} to{' '}
                            {formatDateTime(c.plannedDeliveryAt)}
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                )}

                <div className="row g-3 mb-3">
                  <div className="col-md-6">
                    <label htmlFor="dispatch-pickup" className="form-label">
                      Planned Pickup Date &amp; Time
                    </label>
                    <input
                      id="dispatch-pickup"
                      type="datetime-local"
                      className={`form-control ${fieldErrors.plannedPickupAt ? 'is-invalid' : ''}`}
                      value={form.plannedPickupAt}
                      onChange={(e) => {
                        setForm((prev) => ({ ...prev, plannedPickupAt: e.target.value }));
                        setFieldErrors((prev) => ({ ...prev, plannedPickupAt: '' }));
                      }}
                      disabled={submitting}
                    />
                    {fieldErrors.plannedPickupAt && (
                      <div className="invalid-feedback">{fieldErrors.plannedPickupAt}</div>
                    )}
                  </div>

                  <div className="col-md-6">
                    <label htmlFor="dispatch-delivery" className="form-label">
                      Planned Delivery Date &amp; Time
                    </label>
                    <input
                      id="dispatch-delivery"
                      type="datetime-local"
                      className={`form-control ${fieldErrors.plannedDeliveryAt ? 'is-invalid' : ''}`}
                      value={form.plannedDeliveryAt}
                      onChange={(e) => {
                        setForm((prev) => ({ ...prev, plannedDeliveryAt: e.target.value }));
                        setFieldErrors((prev) => ({ ...prev, plannedDeliveryAt: '' }));
                      }}
                      disabled={submitting}
                    />
                    {fieldErrors.plannedDeliveryAt && (
                      <div className="invalid-feedback">{fieldErrors.plannedDeliveryAt}</div>
                    )}
                  </div>
                </div>

                <div className="mb-4">
                  <label htmlFor="dispatch-remarks" className="form-label">
                    Coordinator Instructions / Remarks (Optional)
                  </label>
                  <textarea
                    id="dispatch-remarks"
                    className="form-control"
                    rows="3"
                    maxLength={2000}
                    placeholder="Handover checkpoint notes and coordination instructions"
                    value={form.remarks}
                    onChange={(e) => setForm((prev) => ({ ...prev, remarks: e.target.value }))}
                    disabled={submitting}
                  />
                </div>

                <div className="d-flex gap-2">
                  <button type="submit" className="btn btn-primary" disabled={submitting}>
                    {submitting ? 'Creating Dispatch...' : 'Create Dispatch & Assign'}
                  </button>
                  <Link className="btn btn-outline-secondary" to="/coordinator/dispatch">
                    Cancel
                  </Link>
                </div>
              </form>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
