import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getOrganizations } from '../../api/partnerApi';
import StatusBadge from '../../components/StatusBadge';
import { ORGANIZATION_TYPES } from '../../utils/constants';

export default function CoordinatorPartnersList() {
  const [filters, setFilters] = useState({
    search: '',
    type: '',
    area: '',
    sort: 'name,asc',
    page: 0,
    size: 10
  });
  const [organizations, setOrganizations] = useState([]);
  const [pageInfo, setPageInfo] = useState({
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true
  });
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadOrganizations = useCallback(async (queryParams) => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getOrganizations(queryParams);
      setOrganizations(data.content || []);
      setPageInfo({
        page: data.page ?? 0,
        size: data.size ?? 10,
        totalElements: data.totalElements ?? 0,
        totalPages: data.totalPages ?? 0,
        first: Boolean(data.first),
        last: Boolean(data.last)
      });
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load verified partner organizations.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOrganizations(filters);
  }, [filters, loadOrganizations]);

  return (
    <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Verified Partner Organizations</h1>
            <p className="text-muted small mb-0">
              Read-only directory of verified humanitarian partner organizations eligible for resource coordination.
            </p>
          </div>
          <Link to="/coordinator/offers" className="btn btn-outline-primary btn-sm">
            Browse Resource Offers
          </Link>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-5">
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Search organization name or contact..."
              value={filters.search}
              onChange={(e) => setFilters((p) => ({ ...p, search: e.target.value, page: 0 }))}
            />
          </div>
          <div className="col-md-4">
            <select
              className="form-select form-select-sm"
              value={filters.type}
              onChange={(e) => setFilters((p) => ({ ...p, type: e.target.value, page: 0 }))}
            >
              <option value="">All Organization Types</option>
              {ORGANIZATION_TYPES.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </div>
          <div className="col-md-3">
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Filter by area..."
              value={filters.area}
              onChange={(e) => setFilters((p) => ({ ...p, area: e.target.value, page: 0 }))}
            />
          </div>
        </div>

        {apiError && <div className="alert alert-danger py-2 small">{apiError}</div>}

        {loading ? (
          <div className="text-center py-4 text-muted">Loading verified organizations...</div>
        ) : organizations.length === 0 ? (
          <div className="alert alert-light border text-muted mb-0">
            No verified partner organizations match your search.
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th>Organization</th>
                  <th>Type</th>
                  <th>Service Area</th>
                  <th>Contact</th>
                  <th>Status</th>
                  <th className="text-end">Details</th>
                </tr>
              </thead>
              <tbody>
                {organizations.map((org) => (
                  <tr key={org.id}>
                    <td className="fw-semibold">{org.name}</td>
                    <td className="small">{org.type}</td>
                    <td className="small">{org.serviceArea}</td>
                    <td className="small text-muted">
                      {org.contactPerson} • {org.contactNumber}
                    </td>
                    <td>
                      <StatusBadge status={org.verificationStatus} />
                    </td>
                    <td className="text-end">
                      <Link
                        className="btn btn-outline-primary btn-sm"
                        to={`/coordinator/partners/${org.id}`}
                      >
                        View Profile
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {pageInfo.totalPages > 1 && (
          <div className="d-flex justify-content-between align-items-center mt-3">
            <span className="small text-muted">
              Page {pageInfo.page + 1} of {pageInfo.totalPages} ({pageInfo.totalElements} verified)
            </span>
            <div className="btn-group btn-group-sm">
              <button
                type="button"
                className="btn btn-outline-secondary"
                disabled={pageInfo.first}
                onClick={() => setFilters((p) => ({ ...p, page: p.page - 1 }))}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-outline-secondary"
                disabled={pageInfo.last}
                onClick={() => setFilters((p) => ({ ...p, page: p.page + 1 }))}
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
