import React from 'react';

export default function LoadingSpinner({ label = 'Loading...' }) {
  return (
    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '2.5rem', gap: '0.75rem', color: '#475569' }}>
      <div
        style={{
          width: 22,
          height: 22,
          border: '3px solid #E2E8F0',
          borderTopColor: '#0D9488',
          borderRadius: '50%',
          animation: 'spin 0.8s linear infinite'
        }}
      />
      <style>{`@keyframes spin { to { transform: rotate(360deg); } }`}</style>
      <span style={{ fontSize: '0.92rem', fontWeight: 500 }}>{label}</span>
    </div>
  );
}
