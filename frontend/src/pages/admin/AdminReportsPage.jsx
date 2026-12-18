import CoordinatorReportsPage from '../coordinator/reports/CoordinatorReportsPage';

export default function AdminReportsPage() {
  return (
    <CoordinatorReportsPage
      reportScope="ADMIN"
      basePath="/admin/reports"
      headingPrefix="System Reports & Analytics"
    />
  );
}
