export default function DashboardEmptyState({ message = 'No records available.' }) {
  return (
    <div className="d-flex align-items-center justify-content-center h-100 p-3 bg-light rounded border text-center">
      <p className="text-muted small mb-0">{message}</p>
    </div>
  );
}
