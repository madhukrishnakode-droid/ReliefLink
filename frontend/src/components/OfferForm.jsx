import { useEffect, useState } from 'react';
import CoordinatePicker from './tracking/CoordinatePicker';
import {
  FRACTIONAL_UNITS,
  MEASUREMENT_UNITS,
  RESOURCE_CATEGORIES
} from '../utils/constants';

function toDateTimeLocal(value) {
  if (!value) {
    return '';
  }
  return String(value).slice(0, 16);
}

export function validateOfferForm(values, minCommittedQty = 0) {
  const errors = {};

  if (!values.resourceName?.trim()) {
    errors.resourceName = 'Resource name is required.';
  } else if (values.resourceName.trim().length > 160) {
    errors.resourceName = 'Resource name must not exceed 160 characters.';
  }

  if (!values.category || !RESOURCE_CATEGORIES.includes(values.category)) {
    errors.category = 'Please select a valid resource category.';
  }

  if (!values.unit || !MEASUREMENT_UNITS.includes(values.unit)) {
    errors.unit = 'Please select a valid measurement unit.';
  }

  const numericQty = Number(values.quantity);
  if (values.quantity === '' || values.quantity === null || values.quantity === undefined) {
    errors.quantity = 'Offered quantity is required.';
  } else if (Number.isNaN(numericQty) || numericQty <= 0) {
    errors.quantity = 'Quantity must be greater than zero.';
  } else if (
    values.unit &&
    !FRACTIONAL_UNITS.includes(values.unit) &&
    !Number.isInteger(numericQty)
  ) {
    errors.quantity = `Fractional quantities are not allowed for unit ${values.unit}.`;
  } else if (minCommittedQty > 0 && numericQty < minCommittedQty) {
    errors.quantity = `Quantity cannot be reduced below existing commitments (${minCommittedQty}).`;
  }

  if (!values.area?.trim()) {
    errors.area = 'Approximate area is required.';
  } else if (values.area.trim().length > 160) {
    errors.area = 'Approximate area must not exceed 160 characters.';
  }

  if (!values.availableFrom) {
    errors.availableFrom = 'Availability start date and time is required.';
  }
  if (!values.availableUntil) {
    errors.availableUntil = 'Availability deadline is required.';
  }

  if (values.availableFrom && values.availableUntil) {
    const startMs = new Date(values.availableFrom).getTime();
    const endMs = new Date(values.availableUntil).getTime();
    if (Number.isNaN(startMs)) {
      errors.availableFrom = 'Please enter a valid start date and time.';
    }
    if (Number.isNaN(endMs)) {
      errors.availableUntil = 'Please enter a valid deadline.';
    } else if (endMs <= Date.now()) {
      errors.availableUntil = 'Availability deadline must be in the future.';
    }
    if (!Number.isNaN(startMs) && !Number.isNaN(endMs) && startMs > endMs) {
      errors.availableFrom = 'Availability start cannot be after availability deadline.';
    }
  }

  const hasLat = values.pickupLatitude !== '' && values.pickupLatitude !== null && values.pickupLatitude !== undefined;
  const hasLng = values.pickupLongitude !== '' && values.pickupLongitude !== null && values.pickupLongitude !== undefined;
  if (hasLat !== hasLng) {
    errors.pickupLatitude = 'Provide both pickup latitude and longitude or leave both blank.';
    errors.pickupLongitude = 'Provide both pickup latitude and longitude or leave both blank.';
  } else if (hasLat && hasLng) {
    const lat = Number(values.pickupLatitude);
    const lng = Number(values.pickupLongitude);
    if (!Number.isFinite(lat) || lat < -90 || lat > 90) {
      errors.pickupLatitude = 'Pickup latitude must be between -90 and 90.';
    }
    if (!Number.isFinite(lng) || lng < -180 || lng > 180) {
      errors.pickupLongitude = 'Pickup longitude must be between -180 and 180.';
    }
  }

  return errors;
}

export default function OfferForm({
  initialValues,
  submitLabel = 'Publish Resource Offer',
  submitting = false,
  serverFieldErrors = {},
  onSubmit,
  onCancel
}) {
  const committedQty =
    Number(initialValues?.reservedQuantity || 0) + Number(initialValues?.deliveredQuantity || 0);
  const hasCommitments = committedQty > 0;

  const [values, setValues] = useState({
    resourceName: initialValues?.resourceName || '',
    category: initialValues?.category || RESOURCE_CATEGORIES[0],
    quantity: initialValues?.quantity ?? '',
    unit: initialValues?.unit || MEASUREMENT_UNITS[0],
    area: initialValues?.area || '',
    pickupLatitude: initialValues?.pickupLatitude ?? '',
    pickupLongitude: initialValues?.pickupLongitude ?? '',
    description: initialValues?.description || '',
    availableFrom: toDateTimeLocal(initialValues?.availableFrom),
    availableUntil: toDateTimeLocal(initialValues?.availableUntil)
  });
  const [fieldErrors, setFieldErrors] = useState({});

  useEffect(() => {
    if (initialValues) {
      setValues({
        resourceName: initialValues.resourceName || '',
        category: initialValues.category || RESOURCE_CATEGORIES[0],
        quantity: initialValues.quantity ?? '',
        unit: initialValues.unit || MEASUREMENT_UNITS[0],
        area: initialValues.area || '',
        pickupLatitude: initialValues.pickupLatitude ?? '',
        pickupLongitude: initialValues.pickupLongitude ?? '',
        description: initialValues.description || '',
        availableFrom: toDateTimeLocal(initialValues.availableFrom),
        availableUntil: toDateTimeLocal(initialValues.availableUntil)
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

    const errors = validateOfferForm(values, committedQty);
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    const formatIso = (dt) => (dt.length === 16 ? `${dt}:00` : dt);

    const payload = {
      resourceName: values.resourceName.trim(),
      category: values.category,
      quantity: Number(values.quantity),
      unit: values.unit,
      area: values.area.trim(),
      description: values.description.trim() || null,
      availableFrom: formatIso(values.availableFrom),
      availableUntil: formatIso(values.availableUntil)
    };
    if (
      values.pickupLatitude !== '' &&
      values.pickupLongitude !== '' &&
      values.pickupLatitude !== null &&
      values.pickupLongitude !== null
    ) {
      payload.pickupLatitude = Number(values.pickupLatitude);
      payload.pickupLongitude = Number(values.pickupLongitude);
    }
    onSubmit(payload);
  };

  const allowsDecimal = FRACTIONAL_UNITS.includes(values.unit);

  return (
    <form onSubmit={handleSubmit} noValidate>
      {hasCommitments && (
        <div className="alert alert-info small" role="note">
          This offer has active reservations or verified deliveries ({committedQty} {values.unit}).
          Category, unit, and area are locked, and quantity cannot be reduced below {committedQty}.
        </div>
      )}

      <div className="mb-3">
        <label htmlFor="offer-resource-name" className="form-label">
          Resource Name
        </label>
        <input
          id="offer-resource-name"
          type="text"
          className={`form-control ${fieldErrors.resourceName ? 'is-invalid' : ''}`}
          value={values.resourceName}
          onChange={handleChange('resourceName')}
          disabled={submitting}
          placeholder="e.g., Bottled Drinking Water Cases"
        />
        {fieldErrors.resourceName && (
          <div className="invalid-feedback">{fieldErrors.resourceName}</div>
        )}
      </div>

      <div className="row">
        <div className="col-md-6 mb-3">
          <label htmlFor="offer-category" className="form-label">
            Resource Category
          </label>
          <select
            id="offer-category"
            className={`form-select ${fieldErrors.category ? 'is-invalid' : ''}`}
            value={values.category}
            onChange={handleChange('category')}
            disabled={submitting || hasCommitments}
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
          <label htmlFor="offer-quantity" className="form-label">
            Offered Quantity
          </label>
          <input
            id="offer-quantity"
            type="number"
            min="0.01"
            step={allowsDecimal ? '0.01' : '1'}
            className={`form-control ${fieldErrors.quantity ? 'is-invalid' : ''}`}
            value={values.quantity}
            onChange={handleChange('quantity')}
            disabled={submitting}
            placeholder="e.g., 50"
          />
          {fieldErrors.quantity && <div className="invalid-feedback">{fieldErrors.quantity}</div>}
        </div>

        <div className="col-md-3 mb-3">
          <label htmlFor="offer-unit" className="form-label">
            Measurement Unit
          </label>
          <select
            id="offer-unit"
            className={`form-select ${fieldErrors.unit ? 'is-invalid' : ''}`}
            value={values.unit}
            onChange={handleChange('unit')}
            disabled={submitting || hasCommitments}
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
        <div className="col-md-6 mb-3">
          <label htmlFor="offer-available-from" className="form-label">
            Available From
          </label>
          <input
            id="offer-available-from"
            type="datetime-local"
            className={`form-control ${fieldErrors.availableFrom ? 'is-invalid' : ''}`}
            value={values.availableFrom}
            onChange={handleChange('availableFrom')}
            disabled={submitting}
          />
          {fieldErrors.availableFrom && (
            <div className="invalid-feedback">{fieldErrors.availableFrom}</div>
          )}
        </div>

        <div className="col-md-6 mb-3">
          <label htmlFor="offer-available-until" className="form-label">
            Available Until
          </label>
          <input
            id="offer-available-until"
            type="datetime-local"
            className={`form-control ${fieldErrors.availableUntil ? 'is-invalid' : ''}`}
            value={values.availableUntil}
            onChange={handleChange('availableUntil')}
            disabled={submitting}
          />
          {fieldErrors.availableUntil && (
            <div className="invalid-feedback">{fieldErrors.availableUntil}</div>
          )}
        </div>
      </div>

      <div className="mb-3">
        <label htmlFor="offer-area" className="form-label">
          Approximate Pickup / Service Area
        </label>
        <input
          id="offer-area"
          type="text"
          className={`form-control ${fieldErrors.area ? 'is-invalid' : ''}`}
          value={values.area}
          onChange={handleChange('area')}
          disabled={submitting || hasCommitments}
          placeholder="e.g., Central Warehouse Zone A"
        />
        {fieldErrors.area && <div className="invalid-feedback">{fieldErrors.area}</div>}
      </div>

      <div className="mb-3">
        <CoordinatePicker
          label="Resource Pickup Point Coordinates (Optional)"
          helperText="Select a partner warehouse or public collection point on the map for volunteer pickup."
          latitude={values.pickupLatitude}
          longitude={values.pickupLongitude}
          variant="pickup"
          disabled={submitting || hasCommitments}
          latError={fieldErrors.pickupLatitude}
          lngError={fieldErrors.pickupLongitude}
          onChange={(lat, lng) =>
            setValues((prev) => ({
              ...prev,
              pickupLatitude: lat,
              pickupLongitude: lng
            }))
          }
        />
      </div>

      <div className="mb-3">
        <label htmlFor="offer-description" className="form-label">
          Description
        </label>
        <textarea
          id="offer-description"
          rows="3"
          maxLength={2000}
          className="form-control"
          value={values.description}
          onChange={handleChange('description')}
          disabled={submitting}
          placeholder="Packaging, storage, or pickup coordination notes"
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
