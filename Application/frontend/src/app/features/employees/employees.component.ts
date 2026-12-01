import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule, Sort } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { debounceTime, distinctUntilChanged, merge } from 'rxjs';
import { ApiService, Employee, EmployeeStatus } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { apiErrorMessage } from '../../core/errors';
import { liveRefresh } from '../../core/live-refresh';
import { NotificationService } from '../../core/notification.service';
import { confirmAction } from '../../shared/confirm-dialog.component';
import { EmployeeFormData, EmployeeFormDialogComponent, EmployeeFormResult } from './employee-form-dialog.component';

export const PAGE_SIZE = 10;
const DEFAULT_SORT: Sort = { active: 'name', direction: 'asc' };

@Component({
  selector: 'app-employees',
  standalone: true,
  imports: [
    DatePipe, ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatTableModule, MatSortModule, MatPaginatorModule, MatProgressBarModule, MatTooltipModule
  ],
  templateUrl: './employees.component.html',
  styleUrl: './employees.component.scss'
})
export class EmployeesComponent implements OnInit {
  private readonly api = inject(ApiService);
  private readonly dialog = inject(MatDialog);
  private readonly notify = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);
  readonly auth = inject(AuthService);

  readonly statuses: EmployeeStatus[] = ['Active', 'On Leave', 'Inactive'];
  readonly pageSize = PAGE_SIZE;
  readonly columns = this.auth.isAdmin
    ? ['name', 'department', 'email', 'phone', 'status', 'actions']
    : ['name', 'department', 'email', 'phone', 'status'];

  readonly search = new FormControl('', { nonNullable: true });
  readonly department = new FormControl('', { nonNullable: true });
  readonly status = new FormControl('', { nonNullable: true });

  readonly employees = signal<Employee[]>([]);
  readonly departments = signal<string[]>([]);
  readonly totalElements = signal(0);
  readonly loading = signal(true);
  readonly error = signal('');
  /** When the table was last read from the database. */
  readonly lastUpdated = signal<Date | null>(null);
  page = 0;
  sort: Sort = DEFAULT_SORT;
  /** Increases with every load so a slow, out-of-date response can't overwrite a newer one. */
  private loadSequence = 0;

  ngOnInit(): void {
    // UC-TXN-06: search is debounced 300ms; dropdown filters apply immediately.
    merge(
      this.search.valueChanges.pipe(debounceTime(300), distinctUntilChanged()),
      this.department.valueChanges,
      this.status.valueChanges
    ).pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => this.applyFilters());
    void this.loadDepartments();
    void this.load();
    // Re-read the directory in the background so changes from other users or tabs show up without a reload.
    liveRefresh(this.destroyRef, () => {
      void this.loadDepartments();
      void this.load({ silent: true });
    });
  }

  refresh(): void {
    void this.loadDepartments();
    void this.load();
  }

  get hasFilters(): boolean {
    return !!(this.search.value || this.department.value || this.status.value);
  }

  clearFilters(): void {
    this.search.setValue('', { emitEvent: false });
    this.department.setValue('', { emitEvent: false });
    this.status.setValue('', { emitEvent: false });
    this.applyFilters();
  }

  applyFilters(): void {
    this.page = 0;
    void this.load();
  }

  onSort(sort: Sort): void {
    this.sort = sort.direction ? sort : DEFAULT_SORT;
    this.page = 0;
    void this.load();
  }

  onPage(event: PageEvent): void {
    this.page = event.pageIndex;
    void this.load();
  }

  /** `silent` is for background refreshes: no progress bar, and never interrupts a load the user started. */
  async load(options: { silent?: boolean } = {}): Promise<void> {
    if (options.silent && this.loading()) return;
    const sequence = ++this.loadSequence;
    if (!options.silent) {
      this.loading.set(true);
      this.error.set('');
    }
    try {
      const result = await this.api.listEmployees({
        page: this.page,
        size: this.pageSize,
        sort: `${this.sort.active},${this.sort.direction}`,
        search: this.search.value.trim(),
        department: this.department.value,
        status: this.status.value
      });
      if (sequence !== this.loadSequence) return;
      this.employees.set(result.items);
      this.totalElements.set(result.totalElements);
      this.lastUpdated.set(new Date());
      this.error.set('');
    } catch (error: unknown) {
      if (sequence !== this.loadSequence) return;
      this.error.set(apiErrorMessage(error, 'Could not load employees. Check the API connection and try again.'));
    } finally {
      if (sequence === this.loadSequence) this.loading.set(false);
    }
  }

  openCreate(): void {
    this.openEditor(null);
  }

  onRowClick(employee: Employee): void {
    if (this.auth.isAdmin) this.openEditor(employee);
  }

  async remove(employee: Employee, event: Event): Promise<void> {
    event.stopPropagation();
    const confirmed = await confirmAction(this.dialog, {
      title: 'Remove employee?',
      message: `${employee.name} will be removed from the active directory and reports.`,
      confirmText: 'Remove',
      destructive: true
    });
    if (!confirmed) return;
    try {
      await this.api.deleteEmployee(employee.id);
      this.notify.success(`${employee.name} was removed.`);
      if (this.employees().length === 1 && this.page > 0) this.page -= 1;
      await this.load();
    } catch (error: unknown) {
      this.notify.error(apiErrorMessage(error, 'Could not remove this employee.'));
    }
  }

  edit(employee: Employee, event: Event): void {
    event.stopPropagation();
    this.openEditor(employee);
  }

  private openEditor(employee: Employee | null): void {
    const ref = this.dialog.open<EmployeeFormDialogComponent, EmployeeFormData, EmployeeFormResult>(
      EmployeeFormDialogComponent,
      { data: { employee, departments: this.departments() }, width: '560px', maxWidth: '94vw', autoFocus: 'first-tabbable' }
    );
    ref.afterClosed().subscribe((result) => {
      if (!result) return;
      this.notify.success(result === 'created' ? 'Employee added.' : 'Employee updated.');
      void this.load();
      void this.loadDepartments();
    });
  }

  private async loadDepartments(): Promise<void> {
    try {
      this.departments.set(await this.api.listDepartments());
    } catch {
      // Non-critical: the filter just shows "All departments".
    }
  }
}
