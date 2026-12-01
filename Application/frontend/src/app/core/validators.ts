import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * Optional leading "+", then 7-15 digits separated by spaces, dashes or parentheses.
 * Mirrors EmployeeRequest.PHONE_PATTERN on the backend.
 */
export const PHONE_PATTERN = /^\+?[ ()-]*(?:\d[ ()-]*){7,15}$/;

/** Empty values pass (combine with Validators.required when the field is mandatory). */
export function phoneValidator(): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const value = String(control.value ?? '').trim();
    return !value || PHONE_PATTERN.test(value) ? null : { phone: true };
  };
}

/** Rejects values made only of whitespace, which Validators.required lets through. */
export function notBlankValidator(): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const value = control.value;
    return typeof value === 'string' && value.length > 0 && value.trim().length === 0 ? { blank: true } : null;
  };
}

/** Group validator: the `from` date must be on or before the `to` date. */
export function dateRangeValidator(fromKey: string, toKey: string): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const from = group.get(fromKey)?.value as Date | null | undefined;
    const to = group.get(toKey)?.value as Date | null | undefined;
    return from && to && from.getTime() > to.getTime() ? { dateRange: true } : null;
  };
}
