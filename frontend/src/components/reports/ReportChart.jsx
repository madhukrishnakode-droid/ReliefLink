import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts';
import DashboardChartCard from '../dashboard/DashboardChartCard';
import { DASHBOARD_STATUS_COLORS } from '../../utils/constants';

export default function ReportChart({
  title,
  subtitle,
  type = 'bar',
  data = [],
  xKey = 'label',
  series = [],
  emptyMessage = 'No data available for chart.'
}) {
  return (
    <DashboardChartCard
      title={title}
      subtitle={subtitle}
      isEmpty={!data || data.length === 0}
      emptyMessage={emptyMessage}
    >
      <ResponsiveContainer width="100%" height={260} minWidth={240} minHeight={220}>
        {type === 'donut' ? (
          <PieChart>
            <Pie
              data={data}
              dataKey={series[0]?.key || 'count'}
              nameKey={xKey}
              cx="50%"
              cy="50%"
              innerRadius={48}
              outerRadius={78}
              isAnimationActive={false}
            >
              {data.map((entry) => (
                <Cell
                  key={entry.status || entry[xKey]}
                  fill={DASHBOARD_STATUS_COLORS[entry.status || entry[xKey]] || '#0d6efd'}
                />
              ))}
            </Pie>
            <Tooltip />
            <Legend />
          </PieChart>
        ) : type === 'line' ? (
          <LineChart data={data}>
            <CartesianGrid strokeDasharray="3 3" />
            <XAxis dataKey={xKey} tick={{ fontSize: 11 }} />
            <YAxis allowDecimals={false} />
            <Tooltip />
            <Legend />
            {series.map((s) => (
              <Line
                key={s.key}
                type="monotone"
                dataKey={s.key}
                name={s.label}
                stroke={s.color || '#0d6efd'}
                strokeWidth={2}
                dot={false}
                isAnimationActive={false}
              />
            ))}
          </LineChart>
        ) : type === 'horizontalBar' ? (
          <BarChart data={data} layout="vertical">
            <CartesianGrid strokeDasharray="3 3" />
            <XAxis type="number" />
            <YAxis dataKey={xKey} type="category" width={115} tick={{ fontSize: 11 }} />
            <Tooltip />
            <Legend />
            {series.map((s) => (
              <Bar
                key={s.key}
                dataKey={s.key}
                name={s.label}
                fill={s.color || '#0d6efd'}
                stackId={s.stackId}
                isAnimationActive={false}
              />
            ))}
          </BarChart>
        ) : (
          <BarChart data={data}>
            <CartesianGrid strokeDasharray="3 3" />
            <XAxis dataKey={xKey} tick={{ fontSize: 11 }} />
            <YAxis />
            <Tooltip />
            <Legend />
            {series.map((s) => (
              <Bar
                key={s.key}
                dataKey={s.key}
                name={s.label}
                fill={s.color || '#198754'}
                stackId={s.stackId}
                isAnimationActive={false}
              />
            ))}
          </BarChart>
        )}
      </ResponsiveContainer>
    </DashboardChartCard>
  );
}
