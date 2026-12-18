import React from 'react';
import { Link } from 'react-router-dom';

export default function LandingPage() {
  return (
    <div style={{ minHeight: '100vh', backgroundColor: '#F6F4EF', color: '#1E2421' }}>
      <header style={{ backgroundColor: '#FFFFFF', borderBottom: '1px solid #DFDBD0', padding: '0.9rem 1.5rem' }}>
        <div style={{ maxWidth: 1120, margin: '0 auto', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem' }}>
            <span className="brand-mark">RL</span>
            <div>
              <div style={{ fontWeight: 700, fontSize: '1.05rem', lineHeight: 1.15 }}>ReliefLink</div>
              <div style={{ fontSize: '0.75rem', color: '#767E79' }}>Humanitarian Aid & Resource Coordination</div>
            </div>
          </div>
          <div style={{ display: 'flex', gap: '0.6rem' }}>
            <Link to="/login" className="btn btn-outline">Sign In</Link>
            <Link to="/register" className="btn btn-primary">Register Organization</Link>
          </div>
        </div>
      </header>

      <main style={{ maxWidth: 1120, margin: '0 auto', padding: '2.5rem 1.5rem' }}>
        <div style={{ maxWidth: 740, marginBottom: '2.25rem' }}>
          <div style={{ fontSize: '0.78rem', fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.06em', color: '#1F513F', marginBottom: '0.5rem' }}>
            Disaster Relief Coordination · SDG 11, 13 & 17
          </div>
          <h1 style={{ fontSize: '2.15rem', lineHeight: 1.2, margin: '0 0 0.9rem', fontWeight: 700, letterSpacing: '-0.02em' }}>
            Connecting field requests directly with verified partner supplies.
          </h1>
          <p style={{ color: '#525B56', fontSize: '1.02rem', margin: '0 0 1.4rem' }}>
            Field Coordinators raise verified resource requirements for disaster-affected locations, Partner Organizations pledge and donate available supplies, Volunteers handle pickup and distribution, and Field Coordinators post distribution photo proof for complete accountability.
          </p>
          <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
            <Link to="/register" className="btn btn-primary">Register Partner NGO</Link>
            <Link to="/login" className="btn btn-outline">Sign In to Portal</Link>
          </div>
        </div>

        <div className="alert alert-warning" style={{ marginBottom: '2rem' }}>
          <div>
            <strong>Non-Emergency Notice:</strong> ReliefLink coordinates planned non-emergency humanitarian supplies and relief logistics. For immediate life-threatening emergencies, please contact local emergency responders.
          </div>
        </div>

        <div className="grid grid-3" style={{ marginBottom: '2rem' }}>
          <div className="card">
            <div className="mono" style={{ fontSize: '0.75rem', color: '#1F513F', fontWeight: 600, marginBottom: '0.35rem' }}>01 · COORDINATOR REQUEST</div>
            <h3 style={{ margin: '0 0 0.4rem', fontSize: '1.02rem' }}>Place-Based Resource Needs</h3>
            <p style={{ margin: 0, color: '#525B56', fontSize: '0.88rem' }}>
              When floods or disasters hit an area, Field Coordinators publish exact item quantities needed for each camp or district.
            </p>
          </div>
          <div className="card">
            <div className="mono" style={{ fontSize: '0.75rem', color: '#1F513F', fontWeight: 600, marginBottom: '0.35rem' }}>02 · NGO DONATION</div>
            <h3 style={{ margin: '0 0 0.4rem', fontSize: '1.02rem' }}>Direct Pledge & Auto-Deduction</h3>
            <p style={{ margin: 0, color: '#525B56', fontSize: '0.88rem' }}>
              Verified NGOs select a place in need and donate stock. Remaining need and organization inventory reduce automatically under transaction locks.
            </p>
          </div>
          <div className="card">
            <div className="mono" style={{ fontSize: '0.75rem', color: '#1F513F', fontWeight: 600, marginBottom: '0.35rem' }}>03 · VOLUNTEER & PROOF</div>
            <h3 style={{ margin: '0 0 0.4rem', fontSize: '1.02rem' }}>Verified Distribution Photos</h3>
            <p style={{ margin: 0, color: '#525B56', fontSize: '0.88rem' }}>
              Volunteers deliver donated items to the field, and Field Coordinators upload proof-of-distribution photos visible to the donating NGO.
            </p>
          </div>
        </div>
      </main>
    </div>
  );
}
