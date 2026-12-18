import React from 'react';

export default function StatCard({ title, value, subtitle, accent = '#1F513F' }) {
  return (
    <div className="card" style={{ borderTop: `3px solid ${accent}`, padding: '1rem 1.1rem' }}>
      <div style={{ fontSize: '0.74rem', fontWeight: 600, color: '#767E79', textTransform: 'uppercase', letterSpacing: '0.04em' }}>
        {title}
      </div>
      <div className="mono" style={{ fontSize: '1.65rem', fontWeight: 600, color: '#1E2421', marginTop: '0.25rem' }}>
        {value ?? 0}
      </div>
      {subtitle && <div style={{ fontSize: '0.76rem', color: '#767E79', marginTop: '0.2rem' }}>{subtitle}</div>}
    </div>
  );
}
