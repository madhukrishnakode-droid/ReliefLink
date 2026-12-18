import DashboardStatCard from '../dashboard/DashboardStatCard';

export default function ReportSummaryCards({ cards = [] }) {
  if (!cards.length) {
    return null;
  }
  return (
    <div className="row g-3 mb-4">
      {cards.map((card) => (
        <div className="col-12 col-sm-6 col-lg-3" key={card.title}>
          <DashboardStatCard
            title={card.title}
            value={card.value}
            subtitle={card.subtitle}
            tone={card.tone || 'primary'}
            to={card.to}
            actionLabel={card.actionLabel}
          />
        </div>
      ))}
    </div>
  );
}
