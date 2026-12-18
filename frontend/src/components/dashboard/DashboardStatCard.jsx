import { Link } from 'react-router-dom';

const TONE_MAP = {
  primary: 'border-primary text-primary',
  success: 'border-success text-success',
  warning: 'border-warning text-warning-emphasis',
  danger: 'border-danger text-danger',
  info: 'border-info text-info-emphasis',
  secondary: 'border-secondary text-secondary'
};

export default function DashboardStatCard({
  title,
  value,
  subtitle,
  tone = 'primary',
  to,
  actionLabel = 'View details'
}) {
  const toneClass = TONE_MAP[tone] || TONE_MAP.primary;

  const content = (
    <div className={`card h-100 shadow-sm border-start border-4 ${toneClass}`}>
      <div className="card-body d-flex flex-column justify-content-between p-3">
        <div>
          <div className="text-muted small fw-semibold text-uppercase">{title}</div>
          <div className="display-6 fw-bold my-1">{value ?? 0}</div>
          {subtitle ? <div className="text-muted small">{subtitle}</div> : null}
        </div>
        {to ? (
          <div className="small fw-semibold mt-2">
            {actionLabel} &rarr;
          </div>
        ) : null}
      </div>
    </div>
  );

  if (!to) {
    return content;
  }

  return (
    <Link to={to} className="text-decoration-none d-block h-100">
      {content}
    </Link>
  );
}
