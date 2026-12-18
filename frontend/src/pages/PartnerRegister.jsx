import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { authApi } from '../api/authApi';
import { extractApiError } from '../api/axiosConfig';
import { ORGANIZATION_TYPES } from '../utils/constants';

export default function PartnerRegister() {
  const [form, setForm] = useState({
    name: '',
    type: 'NGO',
    contactPerson: '',
    phone: '',
    serviceArea: '',
    email: '',
    password: '',
    confirmPassword: '',
    registrationNumber: '',
    certificateNumber: '',
    website: '',
    verificationDocumentRef: '',
    description: ''
  });
  const [certificateFile, setCertificateFile] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [apiError, setApiError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [registeredOrg, setRegisteredOrg] = useState(null);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setFieldErrors((prev) => ({ ...prev, [name]: '' }));
  };

  const handleFileChange = (e) => {
    const file = e.target.files?.[0] || null;
    setFieldErrors((prev) => ({ ...prev, certificateFile: '' }));
    if (file && file.size > 5 * 1024 * 1024) {
      setFieldErrors((prev) => ({ ...prev, certificateFile: 'Certificate file must not exceed 5 MB.' }));
      setCertificateFile(null);
      return;
    }
    setCertificateFile(file);
  };

  const validateClient = () => {
    const errors = {};
    if (!form.name.trim() || form.name.trim().length < 2) errors.name = 'Organization name must be at least 2 characters.';
    if (!form.certificateNumber.trim()) errors.certificateNumber = 'NGO / Organization certificate number is required.';
    if (!certificateFile) errors.certificateFile = 'Please upload your NGO registration certificate (PDF, JPG, or PNG).';
    if (!form.contactPerson.trim() || form.contactPerson.trim().length < 2) errors.contactPerson = 'Contact person name is required.';
    if (!/^[0-9]{10}$/.test(form.phone.trim())) errors.phone = 'Phone number must be exactly 10 digits.';
    if (!form.serviceArea.trim() || form.serviceArea.trim().length < 2) errors.serviceArea = 'Service area is required.';
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) errors.email = 'Valid email address is required.';
    if (form.password.length < 8) errors.password = 'Password must be at least 8 characters.';
    if (form.password !== form.confirmPassword) errors.confirmPassword = 'Passwords do not match.';
    return errors;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setApiError('');
    const clientErrors = validateClient();
    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    setSubmitting(true);
    try {
      const { confirmPassword, ...payload } = form;
      const result = await authApi.registerPartner(payload, certificateFile);
      setRegisteredOrg(result);
    } catch (err) {
      const parsed = extractApiError(err, 'Registration failed');
      setApiError(parsed.message);
      setFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  };

  if (registeredOrg) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1.5rem' }}>
        <div className="card" style={{ maxWidth: 540, width: '100%' }}>
          <h2 style={{ marginTop: 0, color: '#1F513F' }}>Registration Submitted</h2>
          <p style={{ color: '#525B56' }}>
            <strong>{registeredOrg.name}</strong> has been registered with status <strong>{registeredOrg.verificationStatus}</strong>.
            {registeredOrg.certificateFileName && (
              <> Uploaded certificate: <span className="mono">{registeredOrg.certificateFileName}</span>.</>
            )}
          </p>
          <div className="alert alert-info" style={{ marginBottom: '1.25rem' }}>
            <div>
              You can sign in now to view your dashboard and active disaster requests. Donating and publishing offers unlocks once a Reviewer approves your NGO certificate.
            </div>
          </div>
          <div style={{ display: 'flex', gap: '0.75rem' }}>
            <Link to="/login" className="btn btn-primary">Sign In</Link>
            <Link to="/" className="btn btn-outline">Home</Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div style={{ minHeight: '100vh', padding: '2rem 1rem', backgroundColor: '#F6F4EF' }}>
      <div style={{ maxWidth: 780, margin: '0 auto' }}>
        <div style={{ marginBottom: '1.1rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <Link to="/" style={{ fontWeight: 700, color: '#1E2421', fontSize: '1rem' }}>
            ← ReliefLink
          </Link>
          <span style={{ fontSize: '0.86rem', color: '#525B56' }}>
            Already registered? <Link to="/login" style={{ color: '#1F513F', fontWeight: 600 }}>Sign in</Link>
          </span>
        </div>

        <div className="card" style={{ padding: '1.5rem' }}>
          <h1 style={{ marginTop: 0, fontSize: '1.45rem', marginBottom: '0.3rem' }}>Partner Organization Registration</h1>
          <p style={{ color: '#525B56', marginTop: 0, marginBottom: '1.25rem', fontSize: '0.88rem' }}>
            Provide your organization details and official NGO certificate credentials for reviewer verification.
          </p>

          {apiError && <div className="alert alert-error" style={{ marginBottom: '1rem' }}>{apiError}</div>}

          <form onSubmit={handleSubmit}>
            <h3 style={{ fontSize: '0.96rem', borderBottom: '1px solid #DFDBD0', paddingBottom: '0.4rem', marginTop: 0 }}>
              1. Organization Details
            </h3>
            <div className="grid grid-2">
              <div className="form-group">
                <label className="form-label">Organization Name *</label>
                <input name="name" className={`form-control ${fieldErrors.name ? 'error' : ''}`} value={form.name} onChange={handleChange} placeholder="e.g. Seva Relief Trust" />
                {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Organization Type *</label>
                <select name="type" className="form-control" value={form.type} onChange={handleChange}>
                  {ORGANIZATION_TYPES.map((t) => (
                    <option key={t.value} value={t.value}>{t.label}</option>
                  ))}
                </select>
                {fieldErrors.type && <span className="field-error">{fieldErrors.type}</span>}
              </div>
            </div>

            <h3 style={{ fontSize: '0.96rem', borderBottom: '1px solid #DFDBD0', paddingBottom: '0.4rem', marginTop: '0.75rem' }}>
              2. NGO Certificate & Verification Credentials
            </h3>
            <div className="grid grid-2">
              <div className="form-group">
                <label className="form-label">NGO Certificate Number *</label>
                <input
                  name="certificateNumber"
                  className={`form-control ${fieldErrors.certificateNumber ? 'error' : ''}`}
                  value={form.certificateNumber}
                  onChange={handleChange}
                  placeholder="e.g. DARPAN-KL-2026-1042 / 80G Reg No."
                />
                {fieldErrors.certificateNumber && <span className="field-error">{fieldErrors.certificateNumber}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Trust / Society Registration No. (Optional)</label>
                <input name="registrationNumber" className="form-control" value={form.registrationNumber} onChange={handleChange} placeholder="e.g. REG/2021/489" />
              </div>
            </div>

            <div className="grid grid-2">
              <div className="form-group">
                <label className="form-label">Upload NGO Certificate (PDF, JPG, PNG, max 5 MB) *</label>
                <input
                  type="file"
                  accept=".pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg"
                  className={`form-control ${fieldErrors.certificateFile ? 'error' : ''}`}
                  onChange={handleFileChange}
                />
                {certificateFile && (
                  <span className="form-hint mono">
                    Selected: {certificateFile.name} ({Math.ceil(certificateFile.size / 1024)} KB)
                  </span>
                )}
                {fieldErrors.certificateFile && <span className="field-error">{fieldErrors.certificateFile}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Website (Optional)</label>
                <input name="website" className="form-control" value={form.website} onChange={handleChange} placeholder="https://example.org" />
              </div>
            </div>

            <div className="form-group">
              <label className="form-label">Organization Description (Optional)</label>
              <textarea name="description" rows="2" className="form-control" value={form.description} onChange={handleChange} placeholder="Relief focus areas, storage capacity, or operational regions" />
            </div>

            <h3 style={{ fontSize: '0.96rem', borderBottom: '1px solid #DFDBD0', paddingBottom: '0.4rem', marginTop: '0.75rem' }}>
              3. Contact Person & Service Area
            </h3>
            <div className="grid grid-3">
              <div className="form-group">
                <label className="form-label">Contact Person *</label>
                <input name="contactPerson" className={`form-control ${fieldErrors.contactPerson ? 'error' : ''}`} value={form.contactPerson} onChange={handleChange} />
                {fieldErrors.contactPerson && <span className="field-error">{fieldErrors.contactPerson}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Phone Number (10 digits) *</label>
                <input name="phone" className={`form-control ${fieldErrors.phone ? 'error' : ''}`} value={form.phone} onChange={handleChange} placeholder="9876543210" />
                {fieldErrors.phone && <span className="field-error">{fieldErrors.phone}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Service Area *</label>
                <input name="serviceArea" className={`form-control ${fieldErrors.serviceArea ? 'error' : ''}`} value={form.serviceArea} onChange={handleChange} placeholder="e.g. Wayanad / Kochi" />
                {fieldErrors.serviceArea && <span className="field-error">{fieldErrors.serviceArea}</span>}
              </div>
            </div>

            <h3 style={{ fontSize: '0.96rem', borderBottom: '1px solid #DFDBD0', paddingBottom: '0.4rem', marginTop: '0.75rem' }}>
              4. Account Login Credentials
            </h3>
            <div className="grid grid-3">
              <div className="form-group">
                <label className="form-label">Account Email *</label>
                <input type="email" name="email" className={`form-control ${fieldErrors.email ? 'error' : ''}`} value={form.email} onChange={handleChange} placeholder="contact@ngo.org" />
                {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Password *</label>
                <input type="password" name="password" className={`form-control ${fieldErrors.password ? 'error' : ''}`} value={form.password} onChange={handleChange} />
                {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
              </div>

              <div className="form-group">
                <label className="form-label">Confirm Password *</label>
                <input type="password" name="confirmPassword" className={`form-control ${fieldErrors.confirmPassword ? 'error' : ''}`} value={form.confirmPassword} onChange={handleChange} />
                {fieldErrors.confirmPassword && <span className="field-error">{fieldErrors.confirmPassword}</span>}
              </div>
            </div>

            <button type="submit" className="btn btn-primary" disabled={submitting} style={{ width: '100%', marginTop: '0.5rem' }}>
              {submitting ? 'Submitting Registration...' : 'Submit Registration & Certificate'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
