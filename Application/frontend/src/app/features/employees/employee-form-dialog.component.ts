import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MAT_FORM_FIELD_DEFAULT_OPTIONS, MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { ApiService, Employee, EmployeeDraft, EmployeeStatus } from '../../core/api.service';
import { apiError, apiErrorMessage } from '../../core/errors';
import { notBlankValidator, phoneValidator } from '../../core/validators';

export interface EmployeeFormData {
  employee: Employee | null;
  departments: string[];
}

export type EmployeeFormResult = 'created' | 'updated';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const FIELDS = ['name', 'department', 'email', 'phone', 'status'] as const;

@Component({
  selector: 'app-employee-form-dialog',
  standalone: true,
  imports: [
    ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule,
    MatInputModule, MatSelectModule, MatAutocompleteModule
  ],
  // Dynamic subscripts let hints and multi-line errors grow instead of overlapping the next row.
  providers: [{ provide: MAT_FORM_FIELD_DEFAULT_OPTIONS, useValue: { subscriptSizing: 'dynamic' } }],
  templateUrl: './employee-form-dialog.component.html',
  styleUrl: './employee-form-dialog.component.scss'
})
export class EmployeeFormDialogComponent {
  private readonly api = inject(ApiService);
  private readonly dialogRef = inject<MatDialogRef<EmployeeFormDialogComponent, EmployeeFormResult>>(MatDialogRef);
  readonly data = inject<EmployeeFormData>(MAT_DIALOG_DATA);
  readonly statuses: EmployeeStatus[] = ['Active', 'On Leave', 'Inactive'];
  readonly isEdit = this.data.employee !== null;

  readonly form = inject(FormBuilder).nonNullable.group({
    name: [this.data.employee?.name ?? '', [Validators.required, notBlankValidator(), Validators.maxLength(160)]],
    department: [this.data.employee?.department ?? '', [Validators.required, notBlankValidator(), Validators.maxLength(120)]],
    email: [this.data.employee?.email ?? '', [
      Validators.required, Validators.email, Validators.pattern(EMAIL_PATTERN), Validators.maxLength(254)
    ]],
    phone: [this.data.employee?.phone ?? '', [phoneValidator(), Validators.maxLength(32)]],
    status: [this.data.employee?.status ?? ('Active' as EmployeeStatus), Validators.required]
  });

  readonly saving = signal(false);
  readonly formError = signal('');

  private readonly departmentInput = toSignal(this.form.controls.department.valueChanges, {
    initialValue: this.form.controls.department.value
  });
  readonly departmentOptions = computed(() => {
    const term = this.departmentInput().trim().toLowerCase();
    return this.data.departments.filter((department) => department.toLowerCase().includes(term));
  });

  async save(): Promise<void> {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.formError.set('');
    const value = this.form.getRawValue();
    const draft: EmployeeDraft = {
      name: value.name.trim(),
      department: value.department.trim(),
      email: value.email.trim(),
      phone: value.phone.trim(),
      status: value.status
    };
    try {
      if (this.data.employee) await this.api.updateEmployee(this.data.employee.id, draft);
      else await this.api.createEmployee(draft);
      this.dialogRef.close(this.isEdit ? 'updated' : 'created');
    } catch (error: unknown) {
      this.applyServerErrors(error);
    } finally {
      this.saving.set(false);
    }
  }

  /** Puts server-side validation and duplicate-email errors on the matching fields. */
  private applyServerErrors(error: unknown): void {
    const { code, details } = apiError(error);
    if (code === 'EMAIL_EXISTS') {
      this.form.controls.email.setErrors({ duplicate: true });
      this.form.controls.email.markAsTouched();
      return;
    }
    let placed = false;
    for (const field of FIELDS) {
      const message = details?.[field];
      if (message) {
        this.form.controls[field].setErrors({ server: message });
        this.form.controls[field].markAsTouched();
        placed = true;
      }
    }
    if (!placed) this.formError.set(apiErrorMessage(error, 'Could not save this employee.'));
  }
}
