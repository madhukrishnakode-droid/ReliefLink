import React, { useEffect, useState } from 'react';
import PartnerLayout from '../layouts/PartnerLayout';
import StatusBadge from '../components/StatusBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import { partnerApi } from '../api/partnerApi';
import { extractApiError } from '../api/axiosConfig';
import { formatDateTime } from '../utils/constants';

export default function PartnerProfile() {
  const [profile, setProfile] = useState(null);
  const [form, setForm] = useState({
    name: '',
    contactPerson: '',
    phone: '',
    serviceArea: '',
    registrationNumber: '',
    certificateNumber: '',
    website: '',
    description: ''
  });
  const [certFile, setCertFile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [uploadingCert, setUploadingCert] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [success, setSuccess] = useState('');

  useEffect(() => {
    partnerApi
      .getMyProfile()
      .then((data) => {
        setProfile(data);
        setForm({
          name: data.name || '',
          contactPerson: data.contactPerson || '',
          phone: data.phone || '',
          serviceArea: data.serviceArea || '',
          registrationNumber: data.registrationNumber || '',
          certificateNumber: data.certificateNumber || '',
          website: data.website || '',
          description: data.description || ''
        });
      })
      .catch((err) => setError(extractApiError(err, 'Failed to load profile').message))
      .finally(() => setLoading(false));
  }, []);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: '' }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    setFieldErrors({});
    setSaving(true);
    try {
      const updated = await partnerApi.updateMyProfile(form);
      setProfile(updated);
      setSuccess('Organization profile updated.');
    } catch (err) {
      const parsed = extractApiError(err, 'Failed to update profile');
      setError(parsed.message);
      setFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSaving(false);
    }
  };

  const handleCertificateUpload = async (e) => {
    e.preventDefault();
    if (!certFile) return;
    setError('');
    setSuccess('');
    setUploadingCert(true);
    try {
      const updated = await partnerApi.uploadMyCertificate(certFile, form.certificateNumber);
      setProfile(updated);
      setCertFile(null);
      setSuccess('NGO certificate uploaded successfully.');
    } catch (err) {
      setError(extractApiError(err, 'Failed to upload certificate').message);
    } finally {
      setUploadingCert(false);
    }
  };

  const handleViewCertificate = async () => {
    try {
      const { url } = await partnerApi.fetchMyCertificateBlob();
      window.open(url, '_blank', 'noopener,noreferrer');
    } catch (err) {
      setError(extractApiError(err, 'Could not open certificate').message);
    }
  };

  if (loading) {
    return <PartnerLayout><LoadingSpinner label="Loading organization profile..." /></PartnerLayout>;
  }

  return (
    <PartnerLayout>
      <div style={{ maxWidth: 840, margin: '0 auto' }}>
        <div className="page-header">
          <div>
            <h1 className="page-title">Organization Profile</h1>
            <p className="page-subtitle mono">
              Organization #{profile?.id} · {profile?.type}
            </p>
          </div>
          <StatusBadge status={profile?.verificationStatus} />
        </div>

        {success && <div className="alert alert-success" style={{ marginBottom: '1rem' }}>{success}</div>}
        {error && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{error}</div>}

        <div className="alert alert-info" style={{ marginBottom: '1rem' }}>
          <div>
            Changing legal identity fields (Organization Name, Registration Number, or Certificate Number) on a verified account triggers re-verification.
          </div>
        </div>

        <div className="card" style={{ marginBottom: '1.25rem' }}>
          <form onSubmit={handleSubmit}>
            <div className="grid grid-2">
              <div className="form-group">
                <label className="form-label">Organization Name</label>
                <input name="name" className={`form-control ${fieldErrors.name ? 'error' : ''}`} value={form.name} onChange={handleChange} required />
                {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Account Email (Read-only)</label>
                <input className="form-control" value={profile?.email || ''} disabled />
              </div>

              <div className="form-group">
                <label className="form-label">Contact Person</label>
                <input name="contactPerson" className={`form-control ${fieldErrors.contactPerson ? 'error' : ''}`} value={form.contactPerson} onChange={handleChange} required />
                {fieldErrors.contactPerson && <span className="field-error">{fieldErrors.contactPerson}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Phone Number (10 digits)</label>
                <input name="phone" className={`form-control ${fieldErrors.phone ? 'error' : ''}`} value={form.phone} onChange={handleChange} required />
                {fieldErrors.phone && <span className="field-error">{fieldErrors.phone}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Service Area</label>
                <input name="serviceArea" className={`form-control ${fieldErrors.serviceArea ? 'error' : ''}`} value={form.serviceArea} onChange={handleChange} required />
                {fieldErrors.serviceArea && <span className="field-error">{fieldErrors.serviceArea}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">NGO Certificate Number</label>
                <input name="certificateNumber" className="form-control" value={form.certificateNumber} onChange={handleChange} />
              </div>

              <div className="form-group">
                <label className="form-label">Trust / Society Registration No.</label>
                <input name="registrationNumber" className="form-control" value={form.registrationNumber} onChange={handleChange} />
              </div>

              <div className="form-group">
                <label className="form-label">Website</label>
                <input name="website" className="form-control" value={form.website} onChange={handleChange} />
              </div>
            </div>

            <div className="form-group">
              <label className="form-label">Description</label>
              <textarea name="description" rows="2" className="form-control" value={form.description} onChange={handleChange} />
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
              <span className="mono" style={{ fontSize: '0.78rem', color: '#767E79' }}>
                Registered: {formatDateTime(profile?.createdAt)} · Updated: {formatDateTime(profile?.updatedAt)}
              </span>
              <button type="submit" className="btn btn-primary" disabled={saving}>
                {saving ? 'Saving...' : 'Save Profile Changes'}
              </button>
            </div>
          </form>
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0, fontSize: '1rem' }}>Uploaded NGO Certificate</h3>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
            <div style={{ fontSize: '0.88rem', color: '#525B56' }}>
              {profile?.hasCertificate ? (
                <>Current file: <strong className="mono">{profile.certificateFileName}</strong></>
              ) : (
                'No certificate file uploaded yet.'
              )}
            </div>
            {profile?.hasCertificate && (
              <button type="button" className="btn btn-outline btn-sm" onClick={handleViewCertificate}>
                View Uploaded Certificate
              </button>
            )}
          </div>

          <form onSubmit={handleCertificateUpload} style={{ display: 'flex', gap: '0.75rem', alignItems: 'center', flexWrap: 'wrap' }}>
            <input
              type="file"
              accept=".pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg"
              className="form-control"
              style={{ flex: 1, minWidth: 240 }}
              onChange={(e) => setCertFile(e.target.files?.[0] || null)}
              required
            />
            <button type="submit" className="btn btn-primary" disabled={uploadingCert || !certFile}>
              {uploadingCert ? 'Uploading...' : 'Upload Certificate'}
            </button>
          </form>
        </div>
      </div>
    </PartnerLayout>
  );
}
