import { useEffect, useState } from 'react';
import { ORGANIZATION_TYPES } from '../utils/constants';

const CONTACT_NUMBER_PATTERN = /^\+?[0-9\s()-]{7,20}$/;

export function validateOrganizationForm(values) {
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

  return errors;
}

export default function OrganizationForm({
  initialValues,
  submitLabel = 'Submit',
  submitting = false,
  lockIdentityFields = false,
  serverFieldErrors = {},
  onSubmit,
  onCancel
}) {
  const [formValues, setFormValues] = useState({
    name: initialValues?.name || '',
    type: initialValues?.type || ORGANIZATION_TYPES[0],
    contactPerson: initialValues?.contactPerson || '',
    contactNumber: initialValues?.contactNumber || '',
    serviceArea: initialValues?.serviceArea || ''
  });
  const [fieldErrors, setFieldErrors] = useState({});

  useEffect(() => {
    setFormValues({
      name: initialValues?.name || '',
      type: initialValues?.type || ORGANIZATION_TYPES[0],
      contactPerson: initialValues?.contactPerson || '',
      contactNumber: initialValues?.contactNumber || '',
      serviceArea: initialValues?.serviceArea || ''
    });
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

  const handleSubmit = (event) => {
    event.preventDefault();
    if (submitting) {
      return;
    }

    const errors = validateOrganizationForm(formValues);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    onSubmit({
      name: formValues.name.trim(),
      type: formValues.type,
      contactPerson: formValues.contactPerson.trim(),
      contactNumber: formValues.contactNumber.trim(),
      serviceArea: formValues.serviceArea.trim()
    });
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
