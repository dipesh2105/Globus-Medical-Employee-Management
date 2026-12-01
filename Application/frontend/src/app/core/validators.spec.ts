import { FormControl, FormGroup } from '@angular/forms';
import { dateRangeValidator, notBlankValidator, phoneValidator } from './validators';

describe('phoneValidator', () => {
  const validate = (value: string | null) => phoneValidator()(new FormControl(value));

  it('accepts empty values because phone is optional', () => {
    expect(validate('')).toBeNull();
    expect(validate(null)).toBeNull();
  });

  it('accepts common phone formats', () => {
    for (const phone of ['555-0101', '+1 (555) 010-1234', '+44 20 7946 0958', '5550101']) {
      expect(validate(phone)).withContext(phone).toBeNull();
    }
  });

  it('rejects letters, too few or too many digits, and unsupported separators', () => {
    for (const phone of ['abc', '555-01', 'call me', '555.0101', '1234567890123456']) {
      expect(validate(phone)).withContext(phone).toEqual({ phone: true });
    }
  });
});

describe('notBlankValidator', () => {
  it('rejects whitespace-only text but allows empty (left to required)', () => {
    expect(notBlankValidator()(new FormControl('   '))).toEqual({ blank: true });
    expect(notBlankValidator()(new FormControl(''))).toBeNull();
    expect(notBlankValidator()(new FormControl('Avery'))).toBeNull();
  });
});

describe('dateRangeValidator', () => {
  const group = (from: Date | null, to: Date | null) =>
    new FormGroup({ from: new FormControl(from), to: new FormControl(to) }, { validators: dateRangeValidator('from', 'to') });

  it('allows from on or before to, and open-ended ranges', () => {
    expect(group(new Date(2026, 11, 1), new Date(2026, 11, 1)).valid).toBeTrue();
    expect(group(new Date(2026, 11, 1), new Date(2026, 11, 31)).valid).toBeTrue();
    expect(group(null, new Date(2026, 11, 31)).valid).toBeTrue();
  });

  it('flags from after to', () => {
    expect(group(new Date(2026, 11, 31), new Date(2026, 11, 1)).hasError('dateRange')).toBeTrue();
  });
});
