import { useEffect, useState } from 'react';
import CoordinatePicker from './tracking/CoordinatePicker';
import {
  FRACTIONAL_UNITS,
  HOUSEHOLD_SIZE_BANDS,
  MEASUREMENT_UNITS,
  NEED_STATUSES,
  RESOURCE_CATEGORIES,
  URGENCY_LEVELS
} from '../utils/constants';

function toDateTimeLocalValue(value) {
  if (!value) {
    return '';
  }
  return String(value).slice(0, 16);
}

export function validateNeedForm(values) {
  const errors = {};

  if (!values.category || !RESOURCE_CATEGORIES.includes(values.category)) {
    errors.category = 'Please select a valid resource category.';
  }

  if (!values.unit || !MEASUREMENT_UNITS.includes(values.unit)) {
    errors.unit = 'Please select a valid measurement unit.';
  }

  const numericQty = Number(values.quantity);
  if (values.quantity === '' || values.quantity === null || values.quantity === undefined) {
    errors.quantity = 'Required quantity is required.';
  } else if (Number.isNaN(numericQty) || numericQty <= 0) {
    errors.quantity = 'Quantity must be greater than zero.';
  } else if (
    values.unit &&
    !FRACTIONAL_UNITS.includes(values.unit) &&
    !Number.isInteger(numericQty)
  ) {
    errors.quantity = `Fractional quantities are not allowed for unit ${values.unit}.`;
  }

  if (!values.urgency || !URGENCY_LEVELS.includes(values.urgency)) {
    errors.urgency = 'Please select an urgency level.';
  }

  if (!values.area?.trim()) {
    errors.area = 'Approximate area is required.';
  } else if (values.area.trim().length > 160) {
    errors.area = 'Approximate area must not exceed 160 characters.';
  }

  if (!values.validUntil) {
    errors.validUntil = 'Validity deadline is required.';
  } else {
    const parsedDate = new Date(values.validUntil);
    if (Number.isNaN(parsedDate.getTime()) || parsedDate.getTime() <= Date.now()) {
      errors.validUntil = 'Validity deadline must be in the future.';
    }
  }

  const hasLat = values.deliveryLatitude !== '' && values.deliveryLatitude !== null && values.deliveryLatitude !== undefined;
  const hasLng = values.deliveryLongitude !== '' && values.deliveryLongitude !== null && values.deliveryLongitude !== undefined;
  if (hasLat !== hasLng) {
    errors.deliveryLatitude = 'Provide both delivery latitude and longitude or leave both blank.';
    errors.deliveryLongitude = 'Provide both delivery latitude and longitude or leave both blank.';
  } else if (hasLat && hasLng) {
    const lat = Number(values.deliveryLatitude);
    const lng = Number(values.deliveryLongitude);
    if (!Number.isFinite(lat) || lat < -90 || lat > 90) {
      errors.deliveryLatitude = 'Delivery latitude must be between -90 and 90.';
    }
    if (!Number.isFinite(lng) || lng < -180 || lng > 180) {
      errors.deliveryLongitude = 'Delivery longitude must be between -180 and 180.';
    }
  }

  return errors;
}

export default function NeedForm({
  initialValues,
  currentStatus = NEED_STATUSES.PENDING,
  submitLabel = 'Submit',
  submitting = false,
  serverFieldErrors = {},
  onSubmit,
  onCancel
}) {
  const isOpen = currentStatus === NEED_STATUSES.OPEN;
  const isPartiallyFulfilled = currentStatus === NEED_STATUSES.PARTIALLY_FULFILLED;
  const lockMaterialFields = isOpen || isPartiallyFulfilled;
  const lockUrgency = isPartiallyFulfilled;

  const [values, setValues] = useState({
    category: initialValues?.category || RESOURCE_CATEGORIES[0],
    quantity: initialValues?.quantity ?? '',
    unit: initialValues?.unit || MEASUREMENT_UNITS[0],
    urgency: initialValues?.urgency || 'MEDIUM',
    area: initialValues?.area || '',
    deliveryLatitude: initialValues?.deliveryLatitude ?? '',
    deliveryLongitude: initialValues?.deliveryLongitude ?? '',
    householdSizeBand: initialValues?.householdSizeBand || 'NOT_SPECIFIED',
    description: initialValues?.description || '',
    validUntil: toDateTimeLocalValue(initialValues?.validUntil)
  });
  const [fieldErrors, setFieldErrors] = useState({});

  useEffect(() => {
    if (initialValues) {
      setValues({
        category: initialValues.category || RESOURCE_CATEGORIES[0],
        quantity: initialValues.quantity ?? '',
        unit: initialValues.unit || MEASUREMENT_UNITS[0],
        urgency: initialValues.urgency || 'MEDIUM',
        area: initialValues.area || '',
        deliveryLatitude: initialValues.deliveryLatitude ?? '',
        deliveryLongitude: initialValues.deliveryLongitude ?? '',
        householdSizeBand: initialValues.householdSizeBand || 'NOT_SPECIFIED',
        description: initialValues.description || '',
        validUntil: toDateTimeLocalValue(initialValues.validUntil)
      });
    }
  }, [initialValues]);

  useEffect(() => {
    if (serverFieldErrors && Object.keys(serverFieldErrors).length > 0) {
      setFieldErrors((prev) => ({ ...prev, ...serverFieldErrors }));
    }
  }, [serverFieldErrors]);

  const handleChange = (field) => (event) => {
    const val = event.target.value;
    setValues((prev) => ({ ...prev, [field]: val }));
  };

  const handleSubmit = (event) => {
    event.preventDefault();
    if (submitting) {
      return;
    }

    const errors = validateNeedForm(values);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    const formattedValidUntil =
      values.validUntil.length === 16 ? `${values.validUntil}:00` : values.validUntil;

    const payload = {
      category: values.category,
      quantity: Number(values.quantity),
      unit: values.unit,
      urgency: values.urgency,
      area: values.area.trim(),
      householdSizeBand: values.householdSizeBand || 'NOT_SPECIFIED',
      description: values.description.trim() || null,
      validUntil: formattedValidUntil
    };
    if (
      values.deliveryLatitude !== '' &&
      values.deliveryLongitude !== '' &&
      values.deliveryLatitude !== null &&
      values.deliveryLongitude !== null
    ) {
      payload.deliveryLatitude = Number(values.deliveryLatitude);
      payload.deliveryLongitude = Number(values.deliveryLongitude);
    }
    onSubmit(payload);
  };

  const allowsDecimal = FRACTIONAL_UNITS.includes(values.unit);

  return (
    <form onSubmit={handleSubmit} noValidate>
      <div className="alert alert-warning small" role="note">
        <strong>Non-Emergency Coordination Notice:</strong> Urgency levels indicate humanitarian
        resource priority only. Immediate threats to life or safety must be directed to official
        emergency services. Do not enter personal beneficiary identities or exact street addresses.
      </div>

      {lockMaterialFields && (
        <div className="alert alert-info small" role="note">
          Verified needs lock category, quantity, measurement unit, approximate area, and validity
          deadline to protect active matching and records.
        </div>
      )}

      <div className="row">
        <div className="col-md-6 mb-3">
          <label htmlFor="need-category" className="form-label">
            Resource Category
          </label>
          <select
            id="need-category"
            className={`form-select ${fieldErrors.category ? 'is-invalid' : ''}`}
            value={values.category}
            onChange={handleChange('category')}
            disabled={submitting || lockMaterialFields}
          >
            {RESOURCE_CATEGORIES.map((cat) => (
              <option key={cat} value={cat}>
                {cat}
              </option>
            ))}
          </select>
          {fieldErrors.category && <div className="invalid-feedback">{fieldErrors.category}</div>}
        </div>

        <div className="col-md-3 mb-3">
          <label htmlFor="need-quantity" className="form-label">
            Required Quantity
          </label>
          <input
            id="need-quantity"
            type="number"
            min="0.01"
            step={allowsDecimal ? '0.01' : '1'}
            className={`form-control ${fieldErrors.quantity ? 'is-invalid' : ''}`}
            value={values.quantity}
            onChange={handleChange('quantity')}
            disabled={submitting || lockMaterialFields}
            placeholder="e.g., 50"
          />
          {fieldErrors.quantity && <div className="invalid-feedback">{fieldErrors.quantity}</div>}
        </div>

        <div className="col-md-3 mb-3">
          <label htmlFor="need-unit" className="form-label">
            Measurement Unit
          </label>
          <select
            id="need-unit"
            className={`form-select ${fieldErrors.unit ? 'is-invalid' : ''}`}
            value={values.unit}
            onChange={handleChange('unit')}
            disabled={submitting || lockMaterialFields}
          >
            {MEASUREMENT_UNITS.map((unit) => (
              <option key={unit} value={unit}>
                {unit}
              </option>
            ))}
          </select>
          {fieldErrors.unit && <div className="invalid-feedback">{fieldErrors.unit}</div>}
        </div>
      </div>

      <div className="row">
        <div className="col-md-4 mb-3">
          <label htmlFor="need-urgency" className="form-label">
            Urgency Level
          </label>
          <select
            id="need-urgency"
            className={`form-select ${fieldErrors.urgency ? 'is-invalid' : ''}`}
            value={values.urgency}
            onChange={handleChange('urgency')}
            disabled={submitting || lockUrgency}
          >
            {URGENCY_LEVELS.map((level) => (
              <option key={level} value={level}>
                {level}
              </option>
            ))}
          </select>
          {fieldErrors.urgency && <div className="invalid-feedback">{fieldErrors.urgency}</div>}
        </div>

        <div className="col-md-4 mb-3">
          <label htmlFor="need-household" className="form-label">
            Household Size Band
          </label>
          <select
            id="need-household"
            className="form-select"
            value={values.householdSizeBand}
            onChange={handleChange('householdSizeBand')}
            disabled={submitting}
          >
            {HOUSEHOLD_SIZE_BANDS.map((band) => (
              <option key={band.value} value={band.value}>
                {band.label}
              </option>
            ))}
          </select>
        </div>

        <div className="col-md-4 mb-3">
          <label htmlFor="need-valid-until" className="form-label">
            Validity Deadline
          </label>
          <input
            id="need-valid-until"
            type="datetime-local"
            className={`form-control ${fieldErrors.validUntil ? 'is-invalid' : ''}`}
            value={values.validUntil}
            onChange={handleChange('validUntil')}
            disabled={submitting || lockMaterialFields}
          />
          {fieldErrors.validUntil && (
            <div className="invalid-feedback">{fieldErrors.validUntil}</div>
          )}
        </div>
      </div>

      <div className="mb-3">
        <label htmlFor="need-area" className="form-label">
          Approximate Community Area
        </label>
        <input
          id="need-area"
          type="text"
          className={`form-control ${fieldErrors.area ? 'is-invalid' : ''}`}
          value={values.area}
          onChange={handleChange('area')}
          disabled={submitting || lockMaterialFields}
          placeholder="e.g., East Coastal Sector / Community Center Zone B"
        />
        {fieldErrors.area && <div className="invalid-feedback">{fieldErrors.area}</div>}
      </div>

      <div className="mb-3">
        <CoordinatePicker
          label="Approximate Delivery / Distribution Point (Optional)"
          helperText="Select a community center or authorized approximate delivery zone. Never enter private home coordinates."
          latitude={values.deliveryLatitude}
          longitude={values.deliveryLongitude}
          variant="delivery"
          disabled={submitting || isPartiallyFulfilled}
          latError={fieldErrors.deliveryLatitude}
          lngError={fieldErrors.deliveryLongitude}
          onChange={(lat, lng) =>
            setValues((prev) => ({
              ...prev,
              deliveryLatitude: lat,
              deliveryLongitude: lng
            }))
          }
        />
      </div>

      <div className="mb-3">
        <label htmlFor="need-description" className="form-label">
          Description
        </label>
        <textarea
          id="need-description"
          rows="3"
          maxLength={2000}
          className="form-control"
          value={values.description}
          onChange={handleChange('description')}
          disabled={submitting}
          placeholder="General non-identifying resource requirements and coordination notes"
        />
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
