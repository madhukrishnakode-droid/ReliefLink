import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, NavLink, useParams } from 'react-router-dom';
import {
  getAllocationReport,
  getAreaReport,
  getCategoryReport,
  getDeliveryPerformanceReport,
  getFulfilmentReport,
  getImpactReport,
  getNeedsReport,
  getPartnerContributionReport,
  getReportOverview,
  getResourceUtilizationReport,
  getTrendReport,
  getVolunteerActivityReport
} from '../../../api/reportApi';
import AllocationStatusBadge from '../../../components/AllocationStatusBadge';
import DispatchStatusBadge from '../../../components/DispatchStatusBadge';
import { NeedStatusBadge, UrgencyBadge } from '../../../components/NeedBadges';
import OfferStatusBadge from '../../../components/OfferStatusBadge';
import StatusBadge from '../../../components/StatusBadge';
import VerificationStatusBadge from '../../../components/VerificationStatusBadge';
import DashboardEmptyState from '../../../components/dashboard/DashboardEmptyState';
import { DashboardErrorState, DashboardLoadingSkeleton } from '../../../components/dashboard/DashboardStates';
import ReportChart from '../../../components/reports/ReportChart';
import ReportFilters from '../../../components/reports/ReportFilters';
import ReportHeader from '../../../components/reports/ReportHeader';
import ReportSummaryCards from '../../../components/reports/ReportSummaryCards';
import ReportTable from '../../../components/reports/ReportTable';
import {
  ALLOCATION_STATUSES,
  DISPATCH_STATUSES,
  NEED_STATUSES,
  OFFER_STATUSES,
  VERIFICATION_STATUSES,
  formatDashboardDateTime
} from '../../../utils/constants';

const REPORT_TABS = [
  { key: 'overview', label: 'Overview', path: '/coordinator/reports' },
  { key: 'fulfilment', label: 'Verified Fulfilment', path: '/coordinator/reports/fulfilment' },
  { key: 'needs', label: 'Community Needs', path: '/coordinator/reports/needs' },
  { key: 'categories', label: 'Categories', path: '/coordinator/reports/categories' },
  { key: 'areas', label: 'Service Areas', path: '/coordinator/reports/areas' },
  { key: 'resources', label: 'Resource Utilization', path: '/coordinator/reports/resources' },
  { key: 'allocations', label: 'Allocations', path: '/coordinator/reports/allocations' },
  { key: 'deliveries', label: 'Delivery Performance', path: '/coordinator/reports/deliveries' },
  { key: 'partners', label: 'Partner Contributions', path: '/coordinator/reports/partners' },
  { key: 'volunteers', label: 'Volunteer Activity', path: '/coordinator/reports/volunteers' },
  { key: 'impact', label: 'SDG Impact', path: '/coordinator/reports/impact' }
];

const DEFAULT_FILTERS = {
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
  mode: 'COHORT',
  grouping: 'DAILY'
};

function defaultSortFor(type) {
  switch (type) {
    case 'areas':
      return 'unmetNeeds,desc';
    case 'deliveries':
      return 'deliveredAt,desc';
    case 'partners':
    case 'volunteers':
      return 'verifiedDeliveryCount,desc';
    default:
      return 'createdAt,desc';
  }
}

function getFilterConfig(type) {
  switch (type) {
    case 'needs':
      return { showUnit: true, statusOptions: Object.values(NEED_STATUSES) };
    case 'resources':
      return { showUnit: true, showPartner: true, statusOptions: Object.values(OFFER_STATUSES) };
    case 'allocations':
      return { showUnit: true, showPartner: true, showVerificationStatus: true, statusOptions: Object.values(ALLOCATION_STATUSES) };
    case 'deliveries':
      return {
        showUnit: true,
        showPartner: true,
        showVolunteer: true,
        showVerificationStatus: true,
        statusOptions: Object.values(DISPATCH_STATUSES)
      };
    case 'fulfilment':
      return { showUnit: true, showMode: true, defaultMode: 'COHORT', statusOptions: ['OPEN', 'PARTIALLY_FULFILLED', 'FULFILLED', 'EXPIRED'] };
    case 'partners':
      return { showPartner: true, statusOptions: Object.values(VERIFICATION_STATUSES) };
    case 'volunteers':
      return { showVolunteer: true };
    case 'overview':
      return { showUnit: true, showPartner: true, showVolunteer: true, showGrouping: true, defaultGrouping: 'DAILY' };
    default:
      return { showUnit: true };
  }
}

export default function CoordinatorReportsPage({
  reportScope = 'COORDINATOR',
  basePath = '/coordinator/reports',
  headingPrefix = 'Reports & Analytics'
} = {}) {
  const { reportType: rawType } = useParams();
  const reportType = REPORT_TABS.some((t) => t.key === rawType) ? rawType : 'overview';
  const tabs = useMemo(
    () =>
      REPORT_TABS.map((t) => ({
        ...t,
        path: t.key === 'overview' ? basePath : `${basePath}/${t.key}`
      })),
    [basePath]
  );
  const requestConfig = useMemo(
    () => (reportScope === 'ADMIN' ? { reportScope: 'ADMIN' } : undefined),
    [reportScope]
  );

  const [filters, setFilters] = useState(DEFAULT_FILTERS);
  const [page, setPage] = useState(0);
  const [sort, setSort] = useState(() => defaultSortFor(reportType));
  const [reportData, setReportData] = useState(null);
  const [trendData, setTrendData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const seqRef = useRef(0);

  useEffect(() => {
    setPage((prev) => (prev === 0 ? prev : 0));
    const nextSort = defaultSortFor(reportType);
    setSort((prev) => (prev === nextSort ? prev : nextSort));
    setFilters((prev) =>
      prev.status === '' && prev.verificationStatus === ''
        ? prev
        : { ...prev, status: '', verificationStatus: '' }
    );
  }, [reportType]);

  const loadReport = useCallback(async () => {
    const seq = ++seqRef.current;
    setLoading(true);
    setError('');
    try {
      const common = { ...filters, page, size: 20, sort };
      const callApi = (fn, params) => (requestConfig ? fn(params, requestConfig) : fn(params));
      let res;
      if (reportType === 'overview') {
        const [ov, tr] = await Promise.all([
          callApi(getReportOverview, filters),
          callApi(getTrendReport, { ...filters, grouping: filters.grouping || 'DAILY' })
        ]);
        if (seq !== seqRef.current) {
          return;
        }
        setReportData(ov);
        setTrendData(tr);
        setLoading(false);
        return;
      }

      if (reportType === 'needs') {
        res = await callApi(getNeedsReport, common);
      } else if (reportType === 'categories') {
        res = await callApi(getCategoryReport, filters);
      } else if (reportType === 'areas') {
        res = await callApi(getAreaReport, { ...filters, sort });
      } else if (reportType === 'resources') {
        res = await callApi(getResourceUtilizationReport, common);
      } else if (reportType === 'allocations') {
        res = await callApi(getAllocationReport, common);
      } else if (reportType === 'deliveries') {
        res = await callApi(getDeliveryPerformanceReport, common);
      } else if (reportType === 'fulfilment') {
        res = await callApi(getFulfilmentReport, common);
      } else if (reportType === 'partners') {
        res = await callApi(getPartnerContributionReport, common);
      } else if (reportType === 'volunteers') {
        res = await callApi(getVolunteerActivityReport, common);
      } else if (reportType === 'impact') {
        const [imp, tr] = await Promise.all([
          callApi(getImpactReport, filters),
          callApi(getTrendReport, { ...filters, grouping: 'WEEKLY' })
        ]);
        if (seq !== seqRef.current) {
          return;
        }
        setReportData(imp);
        setTrendData(tr);
        setLoading(false);
        return;
      }

      if (seq === seqRef.current) {
        setReportData(res);
      }
    } catch (err) {
      if (seq === seqRef.current) {
        setError(err?.response?.data?.message || 'Unable to load analytical report.');
      }
    } finally {
      if (seq === seqRef.current) {
        setLoading(false);
      }
    }
  }, [reportType, filters, page, sort, requestConfig]);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  const handleApplyFilters = (next) => {
    setFilters(next);
    setPage(0);
  };

  const handleResetFilters = (empty) => {
    setFilters(empty);
    setPage(0);
  };

  const filterConfig = useMemo(() => getFilterConfig(reportType), [reportType]);
  const activeTab = tabs.find((t) => t.key === reportType) || tabs[0];

  const renderSummaryCards = () => {
    if (!reportData) {
      return [];
    }
    if (reportType === 'overview') {
      return [
        {
          title: 'Eligible Verified Needs',
          value: reportData.eligibleVerifiedNeeds,
          subtitle: `Active Open: ${reportData.activeOpenNeeds} • Expired: ${reportData.expiredNeeds}`,
          tone: 'primary'
        },
        {
          title: 'Avg Verified Fulfilment',
          value: reportData.averageVerifiedNeedFulfilmentPercentage !== null
            ? `${reportData.averageVerifiedNeedFulfilmentPercentage}%`
            : 'N/A',
          subtitle: `Fully Fulfilled Rate: ${reportData.fullyFulfilledNeedRate ?? 'N/A'}%`,
          tone: 'success'
        },
        {
          title: 'Verified Deliveries',
          value: reportData.verifiedDeliveryCount,
          subtitle: `Reported: ${reportData.reportedDeliveryCount} • Pending Verif: ${reportData.pendingDeliveryVerificationCount}`,
          tone: 'info'
        },
        {
          title: 'On-Time Delivery Rate',
          value: reportData.onTimeDeliveryRate !== null ? `${reportData.onTimeDeliveryRate}%` : 'N/A',
          subtitle: `${reportData.participatingPartnerCount} Partners • ${reportData.participatingVolunteerCount} Volunteers`,
          tone: 'warning'
        }
      ];
    }

    const s = reportData.summary || {};
    if (reportType === 'fulfilment') {
      return [
        { title: 'Eligible Needs', value: s.eligibleVerifiedNeeds ?? 0, tone: 'primary' },
        { title: 'Fully Fulfilled Needs', value: s.fullyFulfilledNeeds ?? 0, subtitle: `Partial: ${s.partiallyFulfilledNeeds ?? 0}`, tone: 'success' },
        {
          title: 'Avg Need Fulfilment',
          value: s.averageVerifiedNeedFulfilmentPercentage !== null && s.averageVerifiedNeedFulfilmentPercentage !== undefined
            ? `${s.averageVerifiedNeedFulfilmentPercentage}%`
            : 'N/A',
          subtitle: s.metricLabel,
          tone: 'info'
        },
        {
          title: s.mode === 'VERIFICATION_ACTIVITY' ? 'Period Verified Deliveries' : 'Fully Fulfilled Rate',
          value: s.mode === 'VERIFICATION_ACTIVITY'
            ? (s.periodVerifiedDeliveryCount ?? 0)
            : (s.fullyFulfilledNeedRate !== null && s.fullyFulfilledNeedRate !== undefined ? `${s.fullyFulfilledNeedRate}%` : 'N/A'),
          tone: 'success'
        }
      ];
    }
    if (reportType === 'deliveries') {
      return [
        { title: 'Physically Delivered', value: s.physicallyDeliveredTasks ?? 0, subtitle: `Applicable Tasks: ${s.totalApplicableTasks ?? 0}`, tone: 'primary' },
        { title: 'Verified Deliveries', value: s.verifiedDeliveries ?? 0, subtitle: `Awaiting Verification: ${s.awaitingVerification ?? 0}`, tone: 'success' },
        { title: 'On-Time Rate', value: s.onTimeDeliveryRate !== null && s.onTimeDeliveryRate !== undefined ? `${s.onTimeDeliveryRate}%` : 'N/A', subtitle: `Late: ${s.lateDeliveries ?? 0} • Avg Delay: ${s.averageLateDeliveryDelayHours ?? 0}h`, tone: 'info' },
        { title: 'Currently Overdue', value: s.currentlyOverdueTasks ?? 0, subtitle: `Rejected Proof: ${s.rejectedDeliveryEvidence ?? 0} • Discrepancies: ${s.unresolvedDiscrepancies ?? 0}`, tone: 'danger' }
      ];
    }
    if (reportType === 'resources') {
      return [
        { title: 'Total Offers', value: s.totalOffers ?? 0, subtitle: `Available Now: ${s.availableOffers ?? 0}`, tone: 'primary' },
        { title: 'Scheduled Upcoming', value: s.scheduledOffers ?? 0, subtitle: `Approaching Expiry (48h): ${s.approachingExpiryOffers ?? 0}`, tone: 'info' },
        { title: 'Exhausted Offers', value: s.exhaustedOffers ?? 0, tone: 'success' },
        { title: 'Expired / Withdrawn', value: (s.expiredOffers ?? 0) + (s.withdrawnOffers ?? 0), subtitle: `Expired: ${s.expiredOffers ?? 0} • Withdrawn: ${s.withdrawnOffers ?? 0}`, tone: 'secondary' }
      ];
    }
    if (reportType === 'allocations') {
      return [
        { title: 'Total Allocations', value: s.totalAllocations ?? 0, tone: 'primary' },
        { title: 'Active Reservations', value: s.activeAllocations ?? 0, subtitle: `Reserved: ${s.reservedAllocations ?? 0} • Dispatched: ${s.dispatchedAllocations ?? 0}`, tone: 'info' },
        { title: 'Fulfilled Allocations', value: s.fulfilledAllocations ?? 0, subtitle: `Cancelled: ${s.cancelledAllocations ?? 0}`, tone: 'success' },
        { title: 'Allocation Fulfilment Rate', value: s.allocationFulfilmentRate !== null && s.allocationFulfilmentRate !== undefined ? `${s.allocationFulfilmentRate}%` : 'N/A', subtitle: s.denominatorDescription, tone: 'success' }
      ];
    }
    if (reportType === 'needs') {
      return [
        { title: 'Total Needs', value: s.totalNeeds ?? 0, subtitle: `Pending Verification: ${s.pendingNeeds ?? 0}`, tone: 'primary' },
        { title: 'Active Open Needs', value: s.activeOpenNeeds ?? 0, subtitle: `Partial: ${s.partiallyFulfilledNeeds ?? 0}`, tone: 'info' },
        { title: 'Fully Fulfilled', value: s.fullyFulfilledNeeds ?? 0, subtitle: `Avg: ${s.averageVerifiedFulfilmentPercentage ?? 'N/A'}%`, tone: 'success' },
        { title: 'Expired / Rejected / Cancelled', value: (s.expiredNeeds ?? 0) + (s.rejectedNeeds ?? 0) + (s.cancelledNeeds ?? 0), tone: 'secondary' }
      ];
    }
    if (reportType === 'partners') {
      return [
        { title: 'Partner Organizations', value: s.organizationCount ?? 0, tone: 'primary' },
        { title: 'Verified Partners', value: s.verifiedOrganizationCount ?? 0, tone: 'success' },
        { title: 'Verified Deliveries', value: s.totalVerifiedDeliveries ?? 0, tone: 'info' }
      ];
    }
    if (reportType === 'volunteers') {
      return [
        { title: 'Registered Volunteers', value: s.totalVolunteers ?? 0, tone: 'primary' },
        { title: 'Active Volunteers', value: s.activeVolunteers ?? 0, tone: 'info' },
        { title: 'Verified Deliveries', value: s.totalVerifiedDeliveries ?? 0, tone: 'success' },
        { title: 'Currently Overdue Tasks', value: s.currentlyOverdueTasks ?? 0, tone: 'danger' }
      ];
    }
    if (reportType === 'categories' || reportType === 'areas') {
      return [
        { title: reportType === 'categories' ? 'Categories Tracked' : 'Service Areas', value: reportType === 'categories' ? (s.categoryCount ?? 0) : (s.areaCount ?? 0), tone: 'primary' },
        { title: 'Eligible Verified Needs', value: s.eligibleVerifiedNeeds ?? 0, tone: 'info' },
        { title: 'Average Verified Fulfilment', value: s.averageVerifiedFulfilmentPercentage !== null && s.averageVerifiedFulfilmentPercentage !== undefined ? `${s.averageVerifiedFulfilmentPercentage}%` : 'N/A', tone: 'success' }
      ];
    }
    return [];
  };

  const renderTableColumns = () => {
    switch (reportType) {
      case 'needs':
        return [
          { key: 'needId', label: 'Need ID', sortKey: 'id', render: (r) => <Link to={`/coordinator/needs/${r.needId}`}>#{r.needId}</Link> },
          { key: 'category', label: 'Category' },
          { key: 'qty', label: 'Required', sortKey: 'quantity', render: (r) => `${r.requiredQuantity} ${r.unit}` },
          { key: 'urgency', label: 'Urgency', sortKey: 'urgency', render: (r) => <UrgencyBadge urgency={r.urgency} /> },
          { key: 'area', label: 'Area' },
          { key: 'status', label: 'Status', render: (r) => <NeedStatusBadge status={r.status} /> },
          { key: 'verified', label: 'Verified Delivered', render: (r) => `${r.verifiedDeliveredQuantity} ${r.unit}` },
          { key: 'pct', label: 'Fulfilment %', sortKey: 'verifiedFulfilmentPercentage', render: (r) => `${r.verifiedFulfilmentPercentage}%` },
          { key: 'createdAt', label: 'Created', sortKey: 'createdAt', render: (r) => formatDashboardDateTime(r.createdAt) }
        ];
      case 'categories':
        return [
          { key: 'category', label: 'Category' },
          { key: 'totalRegisteredNeeds', label: 'Total Needs' },
          { key: 'eligibleVerifiedNeeds', label: 'Eligible Verified' },
          { key: 'activeOpenNeeds', label: 'Active Open' },
          { key: 'partiallyFulfilledNeeds', label: 'Partial' },
          { key: 'fullyFulfilledNeeds', label: 'Fulfilled' },
          { key: 'verifiedDeliveryCount', label: 'Verified Deliveries' },
          { key: 'avg', label: 'Avg Fulfilment %', render: (r) => r.averageVerifiedFulfilmentPercentage !== null ? `${r.averageVerifiedFulfilmentPercentage}%` : 'N/A' },
          { key: 'units', label: 'Unit Summaries', render: (r) => (r.unitSummaries || []).map((u) => `${u.verifiedDeliveredQuantity}/${u.requiredQuantity} ${u.unit}`).join('; ') || '—' }
        ];
      case 'areas':
        return [
          { key: 'area', label: 'Service Area', sortKey: 'area' },
          { key: 'totalRegisteredNeeds', label: 'Total Needs' },
          { key: 'eligibleVerifiedNeeds', label: 'Eligible Verified' },
          { key: 'urgentActiveNeeds', label: 'High/Critical Active', sortKey: 'urgentNeeds' },
          { key: 'remainingUnmetNeeds', label: 'Unmet Needs', sortKey: 'unmetNeeds' },
          { key: 'verifiedDeliveryCount', label: 'Verified Deliveries' },
          { key: 'avg', label: 'Avg Fulfilment %', sortKey: 'lowestFulfilment', render: (r) => r.averageVerifiedFulfilmentPercentage !== null ? `${r.averageVerifiedFulfilmentPercentage}%` : 'N/A' }
        ];
      case 'resources':
        return [
          { key: 'offerId', label: 'Offer', sortKey: 'id', render: (r) => <Link to={`/coordinator/offers/${r.offerId}`}>#{r.offerId} {r.resourceName}</Link> },
          { key: 'partnerName', label: 'Partner' },
          { key: 'category', label: 'Category' },
          { key: 'offered', label: 'Offered', sortKey: 'offeredQuantity', render: (r) => `${r.originalOfferedQuantity} ${r.unit}` },
          { key: 'reserved', label: 'Reserved', render: (r) => `${r.activeReservedQuantity} ${r.unit}` },
          { key: 'verified', label: 'Verified Delivered', render: (r) => `${r.verifiedDeliveredQuantity} ${r.unit}` },
          { key: 'uncommitted', label: 'Uncommitted', render: (r) => `${r.remainingUncommittedQuantity} ${r.unit}` },
          { key: 'allocatable', label: 'Allocatable Now', render: (r) => `${r.currentlyAllocatableQuantity} ${r.unit}` },
          { key: 'verUtil', label: 'Verified Util %', sortKey: 'verifiedUtilizationPercentage', render: (r) => `${r.verifiedUtilizationPercentage}%` },
          { key: 'status', label: 'Status', render: (r) => <OfferStatusBadge status={r.status} /> }
        ];
      case 'allocations':
        return [
          { key: 'allocationId', label: 'Allocation', sortKey: 'id', render: (r) => <Link to={`/coordinator/allocations/${r.allocationId}`}>#{r.allocationId}</Link> },
          { key: 'resourceName', label: 'Resource' },
          { key: 'partnerName', label: 'Partner' },
          { key: 'qty', label: 'Allocated Qty', sortKey: 'allocatedQuantity', render: (r) => `${r.allocatedQuantity} ${r.unit}` },
          { key: 'deliveryArea', label: 'Delivery Area' },
          { key: 'status', label: 'Allocation Status', sortKey: 'status', render: (r) => <AllocationStatusBadge status={r.status} /> },
          { key: 'dispatchStatus', label: 'Dispatch', render: (r) => r.dispatchStatus || '—' },
          { key: 'verificationStatus', label: 'Verification', render: (r) => r.verificationStatus ? <VerificationStatusBadge status={r.verificationStatus} /> : '—' },
          { key: 'createdAt', label: 'Created', sortKey: 'createdAt', render: (r) => formatDashboardDateTime(r.createdAt) }
        ];
      case 'deliveries':
        return [
          { key: 'dispatchId', label: 'Dispatch', sortKey: 'id', render: (r) => <Link to={`/coordinator/deliveries/${r.dispatchId}`}>#{r.dispatchId}</Link> },
          { key: 'resourceName', label: 'Resource' },
          { key: 'volunteerName', label: 'Volunteer' },
          { key: 'qty', label: 'Verified / Alloc', render: (r) => `${r.verifiedDeliveredQuantity} / ${r.allocatedQuantity} ${r.unit}` },
          { key: 'dispatchStatus', label: 'Dispatch', render: (r) => <DispatchStatusBadge status={r.dispatchStatus} overdue={r.overdue} /> },
          { key: 'verificationStatus', label: 'Verification', render: (r) => r.verificationStatus ? <VerificationStatusBadge status={r.verificationStatus} hasDiscrepancy={r.hasDiscrepancy} /> : '—' },
          { key: 'onTime', label: 'On Time', render: (r) => r.onTime === null ? '—' : r.onTime ? 'Yes' : 'Late' },
          { key: 'deliveryDelayHours', label: 'Delivery Delay (h)', sortKey: 'deliveryDelayHours' },
          { key: 'verificationDelayHours', label: 'Verif Delay (h)', sortKey: 'verificationDelayHours' }
        ];
      case 'fulfilment':
        return [
          { key: 'needId', label: 'Need ID', sortKey: 'id', render: (r) => <Link to={`/coordinator/needs/${r.needId}`}>#{r.needId}</Link> },
          { key: 'category', label: 'Category' },
          { key: 'area', label: 'Service Area' },
          { key: 'req', label: 'Required', render: (r) => `${r.requiredQuantity} ${r.unit}` },
          { key: 'res', label: 'Reserved', render: (r) => `${r.activeReservedQuantity} ${r.unit}` },
          { key: 'ver', label: 'Verified Delivered', render: (r) => `${r.verifiedDeliveredQuantity} ${r.unit}` },
          { key: 'rem', label: 'Remaining Unfulfilled', sortKey: 'remainingUnfulfilledQuantity', render: (r) => `${r.remainingUnfulfilledQuantity} ${r.unit}` },
          { key: 'pct', label: 'Verified %', sortKey: 'verifiedFulfilmentPercentage', render: (r) => `${r.verifiedFulfilmentPercentage}%` },
          { key: 'status', label: 'Status', render: (r) => <NeedStatusBadge status={r.status} /> }
        ];
      case 'partners':
        return [
          { key: 'organizationName', label: 'Organization', sortKey: 'organizationName', render: (r) => <Link to={`/coordinator/partners/${r.organizationId}`}>{r.organizationName}</Link> },
          { key: 'organizationType', label: 'Type' },
          { key: 'serviceArea', label: 'Service Area' },
          { key: 'verificationStatus', label: 'Status', render: (r) => <StatusBadge status={r.verificationStatus} /> },
          { key: 'publishedOfferCount', label: 'Offers', sortKey: 'publishedOfferCount' },
          { key: 'activeAllocationCount', label: 'Active Allocs' },
          { key: 'verifiedDeliveryCount', label: 'Verified Deliveries', sortKey: 'verifiedDeliveryCount' },
          { key: 'util', label: 'Verified Util %', render: (r) => r.verifiedUtilizationPercentage !== null ? `${r.verifiedUtilizationPercentage}%` : 'N/A' },
          { key: 'quantities', label: 'Compatible Verified Quantities', render: (r) => (r.compatibleQuantities || []).map((q) => `${q.category}: ${q.verifiedDeliveredQuantity} ${q.unit}`).join('; ') || '—' }
        ];
      case 'volunteers':
        return [
          { key: 'volunteerName', label: 'Volunteer', sortKey: 'volunteerName' },
          { key: 'assignedTaskCount', label: 'Assigned' },
          { key: 'acceptedTaskCount', label: 'Accepted' },
          { key: 'pickedUpTaskCount', label: 'Picked Up' },
          { key: 'physicallyDeliveredTaskCount', label: 'Phys. Delivered', sortKey: 'physicallyDeliveredTaskCount' },
          { key: 'verifiedDeliveryCount', label: 'Verified', sortKey: 'verifiedDeliveryCount' },
          { key: 'pendingVerificationCount', label: 'Pending Verif' },
          { key: 'currentlyOverdueTaskCount', label: 'Overdue', sortKey: 'currentlyOverdueTaskCount' },
          { key: 'onTimeRate', label: 'On-Time Rate', render: (r) => r.onTimeDeliveryRate !== null ? `${r.onTimeDeliveryRate}%` : 'N/A' },
          { key: 'histAccepted', label: 'Audit Accepted / Declined', render: (r) => `${r.historicalAcceptedEvents} / ${r.historicalDeclinedEvents}` }
        ];
      default:
        return [];
    }
  };

  return (
    <div data-testid={reportScope === 'ADMIN' ? 'admin-reports-page' : 'coordinator-reports-page'}>
      <ReportHeader
        title={`${headingPrefix} — ${activeTab.label}`}
        subtitle={
          reportScope === 'ADMIN'
            ? 'System-wide operational oversight, verified humanitarian outcomes, and partner impact reports.'
            : 'Service-area humanitarian outcomes, delivery performance, resource utilization, and SDG-aligned indicators.'
        }
        dateBasis={reportData?.appliedFilters?.dateBasis || reportData?.dateBasisSummary}
        generatedAt={reportData?.generatedAt}
        appliedFilters={reportData?.appliedFilters || filters}
        exportType={reportType === 'overview' ? null : reportType}
        exportConfig={requestConfig}
        exportDisabled={loading || !reportData}
      />

      {/* Report Tabs */}
      <ul className="nav nav-pills flex-wrap gap-1 mb-4">
        {tabs.map((tab) => (
          <li className="nav-item" key={tab.key}>
            <NavLink
              to={tab.path}
              end
              className={() =>
                `nav-link btn-sm py-1 px-2 ${reportType === tab.key ? 'active' : 'bg-white border text-dark'}`
              }
            >
              {tab.label}
            </NavLink>
          </li>
        ))}
      </ul>

      <ReportFilters
        config={filterConfig}
        initialValues={filters}
        onApply={handleApplyFilters}
        onReset={handleResetFilters}
      />

      {error ? <DashboardErrorState message={error} onRetry={loadReport} /> : null}

      {loading && !reportData ? (
        <DashboardLoadingSkeleton />
      ) : reportData ? (
        <>
          <ReportSummaryCards cards={renderSummaryCards()} />

          {reportType === 'overview' && trendData ? (
            <div className="row g-3 mb-4">
              <div className="col-12">
                <ReportChart
                  title={`Operational & Verification Trends (${trendData.grouping})`}
                  subtitle="Distinct records grouped chronologically by event timestamp"
                  type="line"
                  data={trendData.series || []}
                  xKey="label"
                  series={[
                    { key: 'needsRegistered', label: 'Needs Registered', color: '#0d6efd' },
                    { key: 'offersPublished', label: 'Offers Published', color: '#6f42c1' },
                    { key: 'deliveriesCompleted', label: 'Physical Deliveries', color: '#fd7e14' },
                    { key: 'deliveriesVerified', label: 'Verified Deliveries', color: '#198754' }
                  ]}
                />
              </div>
            </div>
          ) : null}

          {reportType === 'impact' ? (
            <>
              <div className="alert alert-info mb-4" role="note">
                <strong>Reporting Scope & Limitations:</strong> {reportData.disclaimerLabel}
              </div>
              <div className="row g-3 mb-4">
                {(reportData.sdgSections || []).map((sec) => (
                  <div className="col-12 col-md-6 col-lg-4" key={sec.sdgCode}>
                    <div className="card h-100 shadow-sm">
                      <div className="card-body p-3">
                        <span className="badge bg-primary mb-2">{sec.sdgCode}</span>
                        <h2 className="h6 mb-1">{sec.sdgTitle}</h2>
                        <p className="text-muted small mb-2">{sec.description}</p>
                        <div className="small">
                          <div>Supported Count: <strong>{sec.needsSupportedCount}</strong></div>
                          <div>Fulfilled / Active Count: <strong>{sec.fullyFulfilledCount}</strong></div>
                          <div>Verified Deliveries: <strong>{sec.verifiedDeliveriesCount}</strong></div>
                          {sec.fulfilmentRatePercentage !== null ? (
                            <div>Rate: <strong>{sec.fulfilmentRatePercentage}%</strong></div>
                          ) : null}
                          {(sec.compatibleQuantities || []).length > 0 ? (
                            <div className="mt-1 text-success">
                              {sec.compatibleQuantities.map((q) => `${q.verifiedDeliveredQuantity} ${q.unit}`).join(' | ')}
                            </div>
                          ) : null}
                        </div>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
              <div className="row g-3 mb-4">
                <div className="col-12 col-lg-6">
                  <ReportChart
                    title="Household Size Band Distribution (Need Records Only)"
                    subtitle="Counts distinct need records; does not estimate unique beneficiaries"
                    type="bar"
                    data={reportData.householdSizeBandDistribution || []}
                    xKey="label"
                    series={[{ key: 'count', label: 'Need Records', color: '#0d6efd' }]}
                  />
                </div>
                <div className="col-12 col-lg-6">
                  {trendData ? (
                    <ReportChart
                      title="Weekly Verified Delivery Trend"
                      type="bar"
                      data={trendData.series || []}
                      xKey="label"
                      series={[{ key: 'deliveriesVerified', label: 'Verified Deliveries', color: '#198754' }]}
                    />
                  ) : null}
                </div>
              </div>
            </>
          ) : null}

          {/* Report-specific charts for tabbed analytical reports */}
          {reportType === 'categories' ? (
            <div className="row g-3 mb-4">
              <div className="col-12">
                <ReportChart
                  title="Category-wise Average Verified Fulfilment (%)"
                  type="bar"
                  data={(reportData.content || []).filter((c) => c.eligibleVerifiedNeeds > 0).map((c) => ({
                    ...c,
                    pct: Number(c.averageVerifiedFulfilmentPercentage ?? 0)
                  }))}
                  xKey="category"
                  series={[{ key: 'pct', label: 'Avg Verified Fulfilment (%)', color: '#198754' }]}
                />
              </div>
            </div>
          ) : null}

          {reportType === 'areas' ? (
            <div className="row g-3 mb-4">
              <div className="col-12">
                <ReportChart
                  title="Service Area Average Verified Fulfilment (%)"
                  type="horizontalBar"
                  data={(reportData.content || []).map((a) => ({
                    ...a,
                    pct: Number(a.averageVerifiedFulfilmentPercentage ?? 0)
                  }))}
                  xKey="area"
                  series={[{ key: 'pct', label: 'Avg Verified Fulfilment (%)', color: '#0d6efd' }]}
                />
              </div>
            </div>
          ) : null}

          {reportType === 'resources' && (reportData.unitSummaries || []).length > 0 ? (
            <div className="row g-3 mb-4">
              <div className="col-12">
                <ReportChart
                  title="Resource Utilization by Category & Measurement Unit"
                  subtitle="Grouped strictly within compatible unit pairs"
                  type="bar"
                  data={(reportData.unitSummaries || []).map((u) => ({
                    label: `${u.category} (${u.unit})`,
                    verified: Number(u.verifiedDeliveredQuantity ?? 0),
                    reserved: Number(u.activeReservedQuantity ?? 0),
                    remaining: Number(u.remainingQuantity ?? 0)
                  }))}
                  xKey="label"
                  series={[
                    { key: 'verified', label: 'Verified Delivered', color: '#198754', stackId: 'u' },
                    { key: 'reserved', label: 'Active Reserved', color: '#0d6efd', stackId: 'u' },
                    { key: 'remaining', label: 'Remaining Uncommitted', color: '#adb5bd', stackId: 'u' }
                  ]}
                />
              </div>
            </div>
          ) : null}

          {reportType !== 'overview' && reportType !== 'impact' ? (
            <ReportTable
              title={`${activeTab.label} Details`}
              columns={renderTableColumns()}
              rows={reportData.content || []}
              sort={sort}
              onSortChange={(nextSort) => {
                setSort(nextSort);
                setPage(0);
              }}
              page={reportData.page ?? 0}
              totalPages={reportData.totalPages ?? 0}
              totalElements={reportData.totalElements ?? 0}
              onPageChange={reportType === 'categories' || reportType === 'areas' ? null : setPage}
              unitSummaries={reportData.unitSummaries || []}
            />
          ) : null}

          {reportType === 'overview' && reportData.eligibleVerifiedNeeds === 0 && reportData.resourceOfferCount === 0 ? (
            <DashboardEmptyState message="No operational records match the selected overview filters." />
          ) : null}
        </>
      ) : null}
    </div>
  );
}
