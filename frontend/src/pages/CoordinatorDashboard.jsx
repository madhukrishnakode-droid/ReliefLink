import React, { useCallback, useEffect, useState } from 'react';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import { requestApi } from '../api/requestApi';
import { extractApiError } from '../api/axiosConfig';
import { RESOURCE_CATEGORIES, UNIT_SUGGESTIONS, formatDateTime } from '../utils/constants';

export default function CoordinatorDashboard() {
  const [requests, setRequests] = useState([]);
  const [donations, setDonations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [newReq, setNewReq] = useState({
    title: '',
    category: 'FOOD',
    place: '',
    disasterType: 'Flood',
    urgency: 'CRITICAL',
    description: '',
    requiredQuantity: '',
    unit: 'kg'
  });
  const [creating, setCreating] = useState(false);

  const [dispatchTarget, setDispatchTarget] = useState(null);
  const [volunteerName, setVolunteerName] = useState('');

  const [proofTarget, setProofTarget] = useState(null);
  const [proofFile, setProofFile] = useState(null);
  const [proofNotes, setProofNotes] = useState('');
  const [uploadingProof, setUploadingProof] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [reqs, dons] = await Promise.all([
        requestApi.getAllRequests(),
        requestApi.getAllDonations()
      ]);
      setRequests(reqs);
      setDonations(dons);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load coordinator data').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCreateRequest = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setCreating(true);
    try {
      await requestApi.createRequest({
        ...newReq,
        requiredQuantity: Number(newReq.requiredQuantity)
      });
      setNotice(`Raised request for ${newReq.place}. NGOs can now view and donate resources.`);
      setNewReq({
        title: '',
        category: 'FOOD',
        place: '',
        disasterType: 'Flood',
        urgency: 'CRITICAL',
        description: '',
        requiredQuantity: '',
        unit: 'kg'
      });
      loadAll();
    } catch (err) {
      setError(extractApiError(err, 'Could not raise request').message);
    } finally {
      setCreating(false);
    }
  };

  const handleDispatchSubmit = async (e) => {
    e.preventDefault();
    if (!dispatchTarget) return;
    setError('');
    try {
      await requestApi.assignVolunteer(dispatchTarget.id, volunteerName);
      setNotice(`Volunteer '${volunteerName}' assigned to donation #${dispatchTarget.id}.`);
      setDispatchTarget(null);
      setVolunteerName('');
      loadAll();
    } catch (err) {
      setError(extractApiError(err, 'Failed to assign volunteer').message);
    }
  };

  const handleProofSubmit = async (e) => {
    e.preventDefault();
    if (!proofTarget || !proofFile) return;
    setError('');
    setUploadingProof(true);
    try {
      await requestApi.uploadProof(proofTarget.id, proofFile, proofNotes);
      setNotice(`Proof of distribution uploaded for donation #${proofTarget.id}. The donating NGO can now view it.`);
      setProofTarget(null);
      setProofFile(null);
      setProofNotes('');
      loadAll();
    } catch (err) {
      setError(extractApiError(err, 'Failed to upload proof photo').message);
    } finally {
      setUploadingProof(false);
    }
  };

  return (
    <PartnerLayout>
      <div className="page-header">
        <div>
          <h1 className="page-title">Field Coordinator Operations</h1>
          <p className="page-subtitle">
            Raise place-specific disaster resource requests, assign volunteers to NGO donations, and upload proof of distribution photos.
          </p>
        </div>
        <button type="button" className="btn btn-outline" onClick={loadAll}>Refresh</button>
      </div>

      {notice && <div className="alert alert-success" style={{ marginBottom: '1rem' }}>{notice}</div>}
      {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

      <div className="card" style={{ marginBottom: '1.25rem' }}>
        <h3 style={{ marginTop: 0, fontSize: '1.05rem' }}>Raise Disaster Resource Request</h3>
        <form onSubmit={handleCreateRequest}>
          <div className="grid grid-3">
            <div className="form-group">
              <label className="form-label">Request Title *</label>
              <input className="form-control" value={newReq.title} onChange={(e) => setNewReq({ ...newReq, title: e.target.value })} placeholder="e.g. Flood Relief Food Kits" required />
            </div>
            <div className="form-group">
              <label className="form-label">Affected Place / Camp *</label>
              <input className="form-control" value={newReq.place} onChange={(e) => setNewReq({ ...newReq, place: e.target.value })} placeholder="e.g. Wayanad Relief Camp 1" required />
            </div>
            <div className="form-group">
              <label className="form-label">Disaster Type</label>
              <input className="form-control" value={newReq.disasterType} onChange={(e) => setNewReq({ ...newReq, disasterType: e.target.value })} placeholder="Flood, Landslide, Cyclone..." />
            </div>
          </div>

          <div className="grid grid-3">
            <div className="form-group">
              <label className="form-label">Category *</label>
              <select className="form-control" value={newReq.category} onChange={(e) => setNewReq({ ...newReq, category: e.target.value })}>
                {RESOURCE_CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Required Quantity *</label>
              <input type="number" step="0.01" min="0.01" className="form-control" value={newReq.requiredQuantity} onChange={(e) => setNewReq({ ...newReq, requiredQuantity: e.target.value })} required />
            </div>
            <div className="form-group">
              <label className="form-label">Unit *</label>
              <input list="coord-units" className="form-control" value={newReq.unit} onChange={(e) => setNewReq({ ...newReq, unit: e.target.value })} required />
              <datalist id="coord-units">
                {UNIT_SUGGESTIONS.map((u) => <option key={u} value={u} />)}
              </datalist>
            </div>
          </div>

          <div className="grid grid-2">
            <div className="form-group">
              <label className="form-label">Urgency</label>
              <select className="form-control" value={newReq.urgency} onChange={(e) => setNewReq({ ...newReq, urgency: e.target.value })}>
                <option value="CRITICAL">CRITICAL</option>
                <option value="HIGH">HIGH</option>
                <option value="MEDIUM">MEDIUM</option>
                <option value="LOW">LOW</option>
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Notes / Distribution Context</label>
              <input className="form-control" value={newReq.description} onChange={(e) => setNewReq({ ...newReq, description: e.target.value })} placeholder="Number of families, camp contact..." />
            </div>
          </div>

          <button type="submit" className="btn btn-primary" disabled={creating}>
            {creating ? 'Publishing Request...' : 'Publish Resource Request'}
          </button>
        </form>
      </div>

      {loading ? (
        <LoadingSpinner label="Loading requests and donations..." />
      ) : (
        <>
          <div className="card" style={{ marginBottom: '1.25rem' }}>
            <h3 style={{ marginTop: 0, fontSize: '1.05rem' }}>Disaster Requests ({requests.length})</h3>
            {requests.length === 0 ? (
              <p style={{ color: '#767E79', margin: 0 }}>No requests raised yet.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Place</th>
                      <th>Title</th>
                      <th>Category</th>
                      <th>Remaining / Required</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {requests.map((r) => (
                      <tr key={r.id}>
                        <td className="mono">#{r.id}</td>
                        <td><strong>{r.place}</strong></td>
                        <td>{r.title}</td>
                        <td>{r.category}</td>
                        <td className="mono"><strong>{r.remainingQuantity}</strong> / {r.requiredQuantity} {r.unit}</td>
                        <td><StatusBadge status={r.status} /></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0, fontSize: '1.05rem' }}>NGO Donations & Proof of Distribution ({donations.length})</h3>
            {donations.length === 0 ? (
              <p style={{ color: '#767E79', margin: 0 }}>No NGO donations received yet.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Donating NGO</th>
                      <th>Place & Category</th>
                      <th>Qty</th>
                      <th>Volunteer</th>
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {donations.map((d) => (
                      <tr key={d.id}>
                        <td className="mono">#{d.id}</td>
                        <td><strong>{d.partnerName}</strong></td>
                        <td>{d.requestPlace} · {d.category}</td>
                        <td className="mono">{d.donatedQuantity} {d.unit}</td>
                        <td>{d.volunteerName || 'Unassigned'}</td>
                        <td><StatusBadge status={d.status} /></td>
                        <td>
                          <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                            {d.status !== 'DISTRIBUTED' && (
                              <button
                                type="button"
                                className="btn btn-outline btn-sm"
                                onClick={() => {
                                  setDispatchTarget(d);
                                  setVolunteerName(d.volunteerName || '');
                                }}
                              >
                                Assign Volunteer
                              </button>
                            )}
                            <button
                              type="button"
                              className="btn btn-primary btn-sm"
                              onClick={() => {
                                setProofTarget(d);
                                setProofFile(null);
                                setProofNotes(d.proofNotes || '');
                              }}
                            >
                              {d.hasProofImage ? 'Update Proof' : 'Upload Proof Photo'}
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}

      {dispatchTarget && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-box">
            <h3 style={{ marginTop: 0 }}>Assign Volunteer — Donation #{dispatchTarget.id}</h3>
            <form onSubmit={handleDispatchSubmit}>
              <div className="form-group">
                <label className="form-label">Volunteer Name *</label>
                <input className="form-control" value={volunteerName} onChange={(e) => setVolunteerName(e.target.value)} placeholder="e.g. Arjun Kumar" required />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setDispatchTarget(null)}>Cancel</button>
                <button type="submit" className="btn btn-primary">Mark Dispatched</button>
              </div>
            </form>
          </div>
        </div>
      )}

      {proofTarget && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-box">
            <h3 style={{ marginTop: 0 }}>Upload Proof of Distribution — Donation #{proofTarget.id}</h3>
            <p style={{ fontSize: '0.86rem', color: '#525B56' }}>
              Place: <strong>{proofTarget.requestPlace}</strong> · {proofTarget.donatedQuantity} {proofTarget.unit} from {proofTarget.partnerName}
            </p>
            <form onSubmit={handleProofSubmit}>
              <div className="form-group">
                <label className="form-label">Distribution Photo (JPG, PNG, WEBP) *</label>
                <input type="file" accept="image/png,image/jpeg,image/webp" className="form-control" onChange={(e) => setProofFile(e.target.files?.[0] || null)} required />
              </div>
              <div className="form-group">
                <label className="form-label">Distribution Summary Notes</label>
                <textarea rows="2" className="form-control" value={proofNotes} onChange={(e) => setProofNotes(e.target.value)} placeholder="e.g. Distributed to 60 families at relief camp" />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setProofTarget(null)}>Cancel</button>
                <button type="submit" className="btn btn-primary" disabled={uploadingProof}>
                  {uploadingProof ? 'Uploading...' : 'Post Proof Photo'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </PartnerLayout>
  );
}
