import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getVolunteers } from '../../../api/volunteerApi';
import { DistributionTabs } from '../../../components/layout/WorkspaceTabs';

export default function CoordinatorVolunteersList() {
  const [filters, setFilters] = useState({
    search: '',
    workload: 'ALL',
    sort: 'name,asc',
    page: 0,
    size: 10
  });
  const [pageData, setPageData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [apiError, setApiError] = useState('');

  const loadVolunteers = useCallback(async () => {
    setLoading(true);
    setApiError('');
    try {
      const data = await getVolunteers(filters);
      setPageData(data);
    } catch (error) {
      setApiError(error?.response?.data?.message || 'Unable to load volunteers.');
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadVolunteers();
  }, [loadVolunteers]);

  const handleFilterChange = (field) => (event) => {
    setFilters((prev) => ({
      ...prev,
      [field]: event.target.value,
      page: 0
    }));
  };

  const volunteers = pageData?.content || [];

  return (
    <>
      <DistributionTabs />
      <div className="card shadow-sm border-0">
      <div className="card-body p-4">
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
          <div>
            <h1 className="h4 mb-1">Volunteer Directory &amp; Workload</h1>
            <p className="text-muted small mb-0">
              View registered volunteers and current dispatch task counts before assigning deliveries.
            </p>
          </div>
          <Link className="btn btn-primary btn-sm" to="/coordinator/dispatch/create">
            Create Dispatch
          </Link>
        </div>

        <div className="row g-2 mb-3">
          <div className="col-md-4">
            <label htmlFor="vol-search" className="form-label small mb-1">
              Search
            </label>
            <input
              id="vol-search"
              type="text"
              className="form-control form-control-sm"
              placeholder="Name, email, or volunteer ID"
              value={filters.search}
              onChange={handleFilterChange('search')}
            />
          </div>
          <div className="col-md-3">
            <label htmlFor="vol-workload" className="form-label small mb-1">
              Workload Filter
            </label>
            <select
              id="vol-workload"
              className="form-select form-select-sm"
              value={filters.workload}
              onChange={handleFilterChange('workload')}
            >
              <option value="ALL">All Volunteers</option>
              <option value="IDLE">Idle (0 Active Tasks)</option>
              <option value="ACTIVE">Has Active Tasks (&gt;0)</option>
              <option value="BUSY">High Workload (&ge;3 Active)</option>
            </select>
          </div>
          <div className="col-md-3">
            <label htmlFor="vol-sort" className="form-label small mb-1">
              Sort By
            </label>
            <select
              id="vol-sort"
              className="form-select form-select-sm"
              value={filters.sort}
              onChange={handleFilterChange('sort')}
            >
              <option value="name,asc">Name (A-Z)</option>
              <option value="name,desc">Name (Z-A)</option>
              <option value="activeTaskCount,asc">Active Tasks (Lowest First)</option>
              <option value="activeTaskCount,desc">Active Tasks (Highest First)</option>
            </select>
          </div>
          <div className="col-md-2 d-flex align-items-end">
            <button
              type="button"
              className="btn btn-outline-secondary btn-sm w-100"
              onClick={() =>
                setFilters({ search: '', workload: 'ALL', sort: 'name,asc', page: 0, size: 10 })
              }
            >
              Reset
            </button>
          </div>
        </div>

        {apiError && (
          <div className="alert alert-danger" role="alert">
            {apiError}
          </div>
        )}

        {loading ? (
          <div className="d-flex justify-content-center py-4">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading volunteers...</span>
            </div>
          </div>
        ) : volunteers.length === 0 ? (
          <div className="alert alert-info mb-0">No registered volunteers matched your filters.</div>
        ) : (
          <>
            <div className="table-responsive">
              <table className="table table-hover align-middle">
                <thead className="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Volunteer Name</th>
                    <th>Authorized Contact</th>
                    <th>Assigned</th>
                    <th>Accepted</th>
                    <th>Active Workload</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {volunteers.map((vol) => (
                    <tr key={vol.id}>
                      <td>#{vol.id}</td>
                      <td className="fw-medium">{vol.name}</td>
                      <td>{vol.authorizedContactInformation}</td>
                      <td>{vol.assignedTaskCount}</td>
                      <td>{vol.acceptedTaskCount}</td>
                      <td>
                        <span className="badge bg-info text-dark">{vol.activeTaskCount} Active</span>
                      </td>
                      <td>
                        <Link
                          className="btn btn-sm btn-outline-primary"
                          to={`/coordinator/dispatch?volunteerId=${vol.id}`}
                        >
                          View Assigned Tasks
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {pageData && (
              <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-3">
                <span className="small text-muted">
                  Page {pageData.page + 1} of {Math.max(1, pageData.totalPages)} ({pageData.totalElements} volunteer
                  {pageData.totalElements === 1 ? '' : 's'})
                </span>
                <div className="d-flex gap-2">
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    disabled={pageData.first}
                    onClick={() => setFilters((prev) => ({ ...prev, page: Math.max(0, prev.page - 1) }))}
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    disabled={pageData.last}
                    onClick={() => setFilters((prev) => ({ ...prev, page: prev.page + 1 }))}
                  >
                    Next
                  </button>
                </div>
              </div>
            )}
          </>
        )}
      </div>
    </div>
    </>
  );
}
