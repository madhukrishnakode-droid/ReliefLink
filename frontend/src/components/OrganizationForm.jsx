import { useEffect, useState } from 'react';
import { ORGANIZATION_TYPES } from '../utils/constants';

const CONTACT_NUMBER_PATTERN = /^\+?[0-9\s()-]{7,20}$/;
const MAX_CERT_BYTES = 5 * 1024 * 1024;
const ALLOWED_CERT_EXTENSIONS = ['.pdf', '.png', '.jpg', '.jpeg'];

export function validateOrganizationForm(values, options = {}) {
  const { requireCertificate = false, requireCertificateFile = false, certificateFile = null } = options;
  const errors = {};
  if (!values.name?.trim()) {
    errors.name = 'Organization name is required.';
  } else if (values.name.trim().length > 160) {
    errors.name = 'Organization name must not exceed 160 characters.';
  }

  if (!values.type || !ORGANIZATION_TYPES.includes(values.type)) {
    errors.type = 'Please select a valid organization type.';
  }

  if (!values.contactPerson?.trim()) {
    errors.contactPerson = 'Contact person is required.';
  } else if (values.contactPerson.trim().length > 120) {
    errors.contactPerson = 'Contact person must not exceed 120 characters.';
  }

  const trimmedNumber = values.contactNumber?.trim() || '';
  const digits = trimmedNumber.replace(/[^0-9]/g, '');
  if (!trimmedNumber) {
    errors.contactNumber = 'Contact number is required.';
  } else if (!CONTACT_NUMBER_PATTERN.test(trimmedNumber) || digits.length < 7 || digits.length > 15) {
    errors.contactNumber = 'Please enter a valid contact number (7 to 15 digits).';
  }

  if (!values.serviceArea?.trim()) {
    errors.serviceArea = 'Service area is required.';
  } else if (values.serviceArea.trim().length > 160) {
    errors.serviceArea = 'Service area must not exceed 160 characters.';
  }

  if (requireCertificate && !values.certificateNumber?.trim()) {
    errors.certificateNumber = 'NGO registration / certificate number is required.';
  } else if (values.certificateNumber && values.certificateNumber.trim().length > 120) {
    errors.certificateNumber = 'Certificate number must not exceed 120 characters.';
  }

  if (requireCertificateFile && !certificateFile) {
    errors.certificateFile = 'Issued NGO certificate file (PDF, PNG, or JPG) is required.';
  } else if (certificateFile) {
    const fileName = (certificateFile.name || '').toLowerCase();
    const validExt = ALLOWED_CERT_EXTENSIONS.some((ext) => fileName.endsWith(ext));
    if (!validExt) {
      errors.certificateFile = 'Certificate must be a PDF, PNG, or JPG file.';
    } else if (certificateFile.size > MAX_CERT_BYTES) {
      errors.certificateFile = 'Certificate file must not exceed 5 MB.';
    }
  }

  return errors;
}

export default function OrganizationForm({
  initialValues,
  submitLabel = 'Submit',
  submitting = false,
  lockIdentityFields = false,
  requireCertificate = false,
  requireCertificateFile = false,
  showCertificateUpload = false,
  serverFieldErrors = {},
  onSubmit,
  onCancel
}) {
  const [formValues, setFormValues] = useState({
    name: initialValues?.name || '',
    type: initialValues?.type || ORGANIZATION_TYPES[0],
    contactPerson: initialValues?.contactPerson || '',
    contactNumber: initialValues?.contactNumber || '',
    serviceArea: initialValues?.serviceArea || '',
    certificateNumber: initialValues?.certificateNumber || ''
  });
  const [certificateFile, setCertificateFile] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});

  useEffect(() => {
    setFormValues({
      name: initialValues?.name || '',
      type: initialValues?.type || ORGANIZATION_TYPES[0],
      contactPerson: initialValues?.contactPerson || '',
      contactNumber: initialValues?.contactNumber || '',
      serviceArea: initialValues?.serviceArea || '',
      certificateNumber: initialValues?.certificateNumber || ''
    });
    setCertificateFile(null);
  }, [initialValues]);

  useEffect(() => {
    if (serverFieldErrors && Object.keys(serverFieldErrors).length > 0) {
      setFieldErrors((prev) => ({ ...prev, ...serverFieldErrors }));
    }
  }, [serverFieldErrors]);

  const handleChange = (field) => (event) => {
    const value = event.target.value;
    setFormValues((prev) => ({ ...prev, [field]: value }));
  };

  const handleFileChange = (event) => {
    const file = event.target.files?.[0] || null;
    setCertificateFile(file);
    setFieldErrors((prev) => ({ ...prev, certificateFile: '' }));
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    if (submitting) {
      return;
    }

    const errors = validateOrganizationForm(formValues, {
      requireCertificate,
      requireCertificateFile,
      certificateFile
    });
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    const cleanedPayload = {
      name: formValues.name.trim(),
      type: formValues.type,
      contactPerson: formValues.contactPerson.trim(),
      contactNumber: formValues.contactNumber.trim(),
      serviceArea: formValues.serviceArea.trim()
    };
    if (formValues.certificateNumber?.trim()) {
      cleanedPayload.certificateNumber = formValues.certificateNumber.trim();
    }
    if (certificateFile) {
      onSubmit(cleanedPayload, certificateFile);
    } else {
      onSubmit(cleanedPayload);
    }
  };

  return (
    <form onSubmit={handleSubmit} noValidate>
      {lockIdentityFields && (
        <div className="alert alert-info small" role="note">
          Organization name, type, and service area are locked after verification to protect
          verified identity records. You may still update your contact person and contact number.
        </div>
      )}

      <div className="mb-3">
        <label htmlFor="org-name" className="form-label">
          Organization Name
        </label>
        <input
          id="org-name"
          type="text"
          className={`form-control ${fieldErrors.name ? 'is-invalid' : ''}`}
          value={formValues.name}
          onChange={handleChange('name')}
          disabled={submitting || lockIdentityFields}
          placeholder="e.g., Hope Relief Foundation"
        />
        {fieldErrors.name && <div className="invalid-feedback">{fieldErrors.name}</div>}
      </div>

      <div className="mb-3">
        <label htmlFor="org-type" className="form-label">
          Organization Type
        </label>
        <select
          id="org-type"
          className={`form-select ${fieldErrors.type ? 'is-invalid' : ''}`}
          value={formValues.type}
          onChange={handleChange('type')}
          disabled={submitting || lockIdentityFields}
        >
          {ORGANIZATION_TYPES.map((orgType) => (
            <option key={orgType} value={orgType}>
              {orgType}
            </option>
          ))}
        </select>
        {fieldErrors.type && <div className="invalid-feedback">{fieldErrors.type}</div>}
      </div>

      <div className="row">
        <div className="col-md-6 mb-3">
          <label htmlFor="org-contact-person" className="form-label">
            Contact Person
          </label>
          <input
            id="org-contact-person"
            type="text"
            className={`form-control ${fieldErrors.contactPerson ? 'is-invalid' : ''}`}
            value={formValues.contactPerson}
            onChange={handleChange('contactPerson')}
            disabled={submitting}
            placeholder="Primary coordinator name"
          />
          {fieldErrors.contactPerson && (
            <div className="invalid-feedback">{fieldErrors.contactPerson}</div>
          )}
        </div>

        <div className="col-md-6 mb-3">
          <label htmlFor="org-contact-number" className="form-label">
            Contact Number
          </label>
          <input
            id="org-contact-number"
            type="text"
            className={`form-control ${fieldErrors.contactNumber ? 'is-invalid' : ''}`}
            value={formValues.contactNumber}
            onChange={handleChange('contactNumber')}
            disabled={submitting}
            placeholder="e.g., +91 9876543210"
          />
          {fieldErrors.contactNumber && (
            <div className="invalid-feedback">{fieldErrors.contactNumber}</div>
          )}
        </div>
      </div>

      <div className="mb-3">
        <label htmlFor="org-service-area" className="form-label">
          Service Area
        </label>
        <input
          id="org-service-area"
          type="text"
          className={`form-control ${fieldErrors.serviceArea ? 'is-invalid' : ''}`}
          value={formValues.serviceArea}
          onChange={handleChange('serviceArea')}
          disabled={submitting || lockIdentityFields}
          placeholder="e.g., Coastal District / Ward 4"
        />
        {fieldErrors.serviceArea && (
          <div className="invalid-feedback">{fieldErrors.serviceArea}</div>
        )}
      </div>

      {(requireCertificate || showCertificateUpload || formValues.certificateNumber) && (
        <div className="row">
          <div className="col-md-6 mb-3">
            <label htmlFor="org-certificate-number" className="form-label">
              NGO Certificate Number
            </label>
            <input
              id="org-certificate-number"
              type="text"
              className={`form-control ${fieldErrors.certificateNumber ? 'is-invalid' : ''}`}
              value={formValues.certificateNumber}
              onChange={handleChange('certificateNumber')}
              disabled={submitting || lockIdentityFields}
              placeholder="e.g., NGO-REG-2026-001"
            />
            {fieldErrors.certificateNumber && (
              <div className="invalid-feedback">{fieldErrors.certificateNumber}</div>
            )}
          </div>

          {showCertificateUpload && !lockIdentityFields && (
            <div className="col-md-6 mb-3">
              <label htmlFor="org-certificate-file" className="form-label">
                Issued NGO Certificate (PDF, PNG, JPG)
              </label>
              <input
                id="org-certificate-file"
                type="file"
                accept=".pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg"
                className={`form-control ${fieldErrors.certificateFile ? 'is-invalid' : ''}`}
                onChange={handleFileChange}
                disabled={submitting}
              />
              {fieldErrors.certificateFile && (
                <div className="invalid-feedback">{fieldErrors.certificateFile}</div>
              )}
              <div className="form-text">Maximum file size: 5 MB.</div>
            </div>
          )}
        </div>
      )}

      <div className="d-flex gap-2">
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? (
            <>
              <span
                className="spinner-border spinner-border-sm me-2"
                role="status"
                aria-hidden="true"
              />
              Saving...
            </>
          ) : (
            submitLabel
          )}
        </button>
        {onCancel && (
          <button
            type="button"
            className="btn btn-outline-secondary"
            onClick={onCancel}
            disabled={submitting}
          >
            Cancel
          </button>
        )}
      </div>
    </form>
  );
}
