import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  getOwnPartnerContributionReport,
  getOwnPartnerResourceReport
} from '../../../api/reportApi';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import StatusBadge from '../../../components/StatusBadge';
import { DashboardErrorState, DashboardLoadingSkeleton } from '../../../components/dashboard/DashboardStates';
import ReportChart from '../../../components/reports/ReportChart';
import ReportFilters from '../../../components/reports/ReportFilters';
import ReportHeader from '../../../components/reports/ReportHeader';
import ReportSummaryCards from '../../../components/reports/ReportSummaryCards';
import ReportTable from '../../../components/reports/ReportTable';
import { OFFER_STATUSES, formatDashboardDateTime } from '../../../utils/constants';

const DEFAULT_FILTERS = {
  from: '',
  to: '',
  category: '',
  area: '',
  status: '',
  unit: ''
};

export default function PartnerReportsPage() {
  const [activeTab, setActiveTab] = useState('contributions');
  const [filters, setFilters] = useState(DEFAULT_FILTERS);
  const [page, setPage] = useState(0);
  const [sort, setSort] = useState('confirmedAt,desc');
  const [reportData, setReportData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const seqRef = useRef(0);

  useEffect(() => {
    setPage(0);
    setSort(activeTab === 'contributions' ? 'confirmedAt,desc' : 'createdAt,desc');
    setFilters((prev) => ({ ...prev, status: '' }));
  }, [activeTab]);

  const loadPartnerReport = useCallback(async () => {
    const seq = ++seqRef.current;
    setLoading(true);
    setError('');
    try {
      const params = { ...filters, page, size: 20, sort };
      const res =
        activeTab === 'contributions'
          ? await getOwnPartnerContributionReport(params)
          : await getOwnPartnerResourceReport(params);
      if (seq === seqRef.current) {
        setReportData(res);
      }
    } catch (err) {
      if (seq === seqRef.current) {
        setError(err?.response?.data?.message || 'Unable to load partner reports.');
      }
    } finally {
      if (seq === seqRef.current) {
        setLoading(false);
      }
    }
  }, [activeTab, filters, page, sort]);

  useEffect(() => {
    loadPartnerReport();
  }, [loadPartnerReport]);

  const orgMissing = reportData?.summary?.organizationProfileExists === false;
  const exportType = activeTab === 'contributions' ? 'partner-contributions' : 'partner-resources';

  return (
    <div data-testid="partner-reports-page">
      <ReportHeader
        title="My Organization Reports"
        subtitle="Verified contribution history and offer resource utilization scoped strictly to your partner organization."
        dateBasis={reportData?.appliedFilters?.dateBasis}
        generatedAt={reportData?.generatedAt}
        appliedFilters={reportData?.appliedFilters || filters}
        exportType={orgMissing ? null : exportType}
        exportDisabled={loading || !reportData}
      />

      <ul className="nav nav-pills gap-2 mb-4">
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link ${activeTab === 'contributions' ? 'active' : 'bg-white border text-dark'}`}
            onClick={() => setActiveTab('contributions')}
          >
            Verified Contributions
          </button>
        </li>
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link ${activeTab === 'resources' ? 'active' : 'bg-white border text-dark'}`}
            onClick={() => setActiveTab('resources')}
          >
            Resource Utilization
          </button>
        </li>
      </ul>

      {orgMissing ? (
        <div className="alert alert-warning d-flex flex-wrap justify-content-between align-items-center gap-2">
          <span>Please register your partner organization profile first to publish offers and view contribution analytics.</span>
          <Link to="/partner/organization/register" className="btn btn-primary btn-sm">
            Register Organization
          </Link>
        </div>
      ) : null}

      <ReportFilters
        config={{
          showUnit: true,
          statusOptions: activeTab === 'resources' ? Object.values(OFFER_STATUSES) : null
        }}
        initialValues={filters}
        onApply={(next) => {
          setFilters(next);
          setPage(0);
        }}
        onReset={(empty) => {
          setFilters(empty);
          setPage(0);
        }}
      />

      {error ? <DashboardErrorState message={error} onRetry={loadPartnerReport} /> : null}

      {loading && !reportData ? (
        <DashboardLoadingSkeleton />
      ) : reportData ? (
        <>
          {activeTab === 'contributions' ? (
            <ReportSummaryCards
              cards={[
                { title: 'Organization', value: reportData.summary?.organizationName || 'Not Registered', tone: 'primary' },
                { title: 'Verified Deliveries', value: reportData.summary?.verifiedDeliveryCount ?? 0, subtitle: 'Excludes unverified deliveries', tone: 'success' },
                { title: 'Compatible Unit Groups', value: (reportData.unitSummaries || []).length, tone: 'info' }
              ]}
            />
          ) : (
            <ReportSummaryCards
              cards={[
                { title: 'Total Offers', value: reportData.summary?.totalOffers ?? 0, subtitle: `Available: ${reportData.summary?.availableOffers ?? 0}`, tone: 'primary' },
                { title: 'Exhausted', value: reportData.summary?.exhaustedOffers ?? 0, tone: 'success' },
                { title: 'Expired', value: reportData.summary?.expiredOffers ?? 0, tone: 'secondary' },
                { title: 'Withdrawn', value: reportData.summary?.withdrawnOffers ?? 0, tone: 'secondary' }
              ]}
            />
          )}

          {(reportData.unitSummaries || []).length > 0 ? (
            <div className="mb-4">
              <ReportChart
                title={
                  activeTab === 'contributions'
                    ? 'Verified Contributions by Category & Unit'
                    : 'Resource Offer Utilization by Category & Unit'
                }
                type="bar"
                data={(reportData.unitSummaries || []).map((u) => ({
                  label: `${u.category} (${u.unit})`,
                  verified: Number(u.verifiedDeliveredQuantity ?? 0),
                  reserved: Number(u.activeReservedQuantity ?? 0),
                  remaining: Number(u.remainingQuantity ?? 0)
                }))}
                xKey="label"
                series={
                  activeTab === 'contributions'
                    ? [{ key: 'verified', label: 'Verified Delivered', color: '#198754' }]
                    : [
                        { key: 'verified', label: 'Verified Delivered', color: '#198754', stackId: 'p' },
                        { key: 'reserved', label: 'Active Reserved', color: '#0d6efd', stackId: 'p' },
                        { key: 'remaining', label: 'Remaining Uncommitted', color: '#adb5bd', stackId: 'p' }
                      ]
                }
              />
            </div>
          ) : null}

          {activeTab === 'contributions' ? (
            <ReportTable
              title="Verified Contributions History"
              rows={reportData.content || []}
              sort={sort}
              onSortChange={(nextSort) => {
                setSort(nextSort);
                setPage(0);
              }}
              page={reportData.page ?? 0}
              totalPages={reportData.totalPages ?? 0}
              totalElements={reportData.totalElements ?? 0}
              onPageChange={setPage}
              unitSummaries={reportData.unitSummaries || []}
              columns={[
                { key: 'allocationId', label: 'Allocation', render: (r) => <Link to={`/partner/allocations/${r.allocationId}`}>#{r.allocationId}</Link> },
                { key: 'resourceName', label: 'Resource' },
                { key: 'category', label: 'Category' },
                { key: 'qty', label: 'Verified Delivered', sortKey: 'verifiedDeliveredQty', render: (r) => `${r.verifiedDeliveredQty} ${r.unit}` },
                { key: 'area', label: 'Delivery Area', sortKey: 'area' },
                { key: 'verificationMethod', label: 'Method', render: (r) => r.verificationMethod ? <StatusBadge status={r.verificationMethod} /> : '—' },
                { key: 'confirmedAt', label: 'Verified At', sortKey: 'confirmedAt', render: (r) => formatDashboardDateTime(r.confirmedAt) }
              ]}
            />
          ) : (
            <ReportTable
              title="My Resource Offer Utilization"
              rows={reportData.content || []}
              sort={sort}
              onSortChange={(nextSort) => {
                setSort(nextSort);
                setPage(0);
              }}
              page={reportData.page ?? 0}
              totalPages={reportData.totalPages ?? 0}
              totalElements={reportData.totalElements ?? 0}
              onPageChange={setPage}
              unitSummaries={reportData.unitSummaries || []}
              columns={[
                { key: 'offerId', label: 'Offer', sortKey: 'id', render: (r) => <Link to={`/partner/offers/${r.offerId}`}>#{r.offerId} {r.resourceName}</Link> },
                { key: 'category', label: 'Category' },
                { key: 'offered', label: 'Offered', sortKey: 'offeredQuantity', render: (r) => `${r.originalOfferedQuantity} ${r.unit}` },
                { key: 'reserved', label: 'Reserved', render: (r) => `${r.activeReservedQuantity} ${r.unit}` },
                { key: 'verified', label: 'Verified Delivered', render: (r) => `${r.verifiedDeliveredQuantity} ${r.unit}` },
                { key: 'uncommitted', label: 'Uncommitted', render: (r) => `${r.remainingUncommittedQuantity} ${r.unit}` },
                { key: 'allocatable', label: 'Allocatable Now', render: (r) => `${r.currentlyAllocatableQuantity} ${r.unit}` },
                { key: 'verUtil', label: 'Verified Util %', sortKey: 'verifiedUtilizationPercentage', render: (r) => `${r.verifiedUtilizationPercentage}%` },
                { key: 'status', label: 'Status', render: (r) => <OfferStatusBadge status={r.status} /> }
              ]}
            />
          )}
        </>
      ) : null}
    </div>
  );
}
