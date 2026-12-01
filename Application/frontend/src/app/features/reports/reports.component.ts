import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule, Sort } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { debounceTime } from 'rxjs';
import { ApiService, Employee, EmployeeFilters, EmployeeStatus, ReportSummary } from '../../core/api.service';
import { apiErrorMessage } from '../../core/errors';
import { NotificationService } from '../../core/notification.service';
import { dateRangeValidator } from '../../core/validators';

const PAGE_SIZE = 10;
const DEFAULT_SORT: Sort = { active: 'name', direction: 'asc' };
const MONTH_NAMES = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export function toIsoDate(date: Date | null): string {
  if (!date) return '';
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}

/** UC-RPT-05 default range: first day of the current month through today. */
function currentMonth(): { fromDate: Date; toDate: Date } {
  const today = new Date();
  return { fromDate: new Date(today.getFullYear(), today.getMonth(), 1), toDate: new Date(today.getFullYear(), today.getMonth(), today.getDate()) };
}

@Component({
  selector: 'app-reports',
  standalone: true,
  imports: [
    DatePipe, ReactiveFormsModule, MatButtonModule, MatDatepickerModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatTableModule, MatSortModule, MatPaginatorModule, MatProgressBarModule
  ],
  providers: [provideNativeDateAdapter()],
  templateUrl: './reports.component.html',
  styleUrl: './reports.component.scss'
})
export class ReportsComponent implements OnInit {
  private readonly api = inject(ApiService);
  private readonly notify = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);

  readonly statuses: EmployeeStatus[] = ['Active', 'On Leave', 'Inactive'];
  readonly columns = ['name', 'department', 'email', 'status', 'createdAt'];
  readonly pageSize = PAGE_SIZE;

  readonly filters = inject(FormBuilder).group({
    search: [''],
    department: [''],
    status: [''],
    fromDate: [currentMonth().fromDate as Date | null],
    toDate: [currentMonth().toDate as Date | null]
  }, { validators: dateRangeValidator('fromDate', 'toDate') });

  readonly employees = signal<Employee[]>([]);
  readonly departments = signal<string[]>([]);
  readonly summary = signal<ReportSummary>({ total: 0, byStatus: {}, byDepartment: {}, byMonth: {} });
  readonly totalElements = signal(0);
  readonly loading = signal(true);
  readonly exporting = signal<'excel' | 'pdf' | null>(null);
  readonly error = signal('');
  page = 0;
  sort: Sort = DEFAULT_SORT;
  /** Increases with every load so a slow, out-of-date response can't overwrite a newer one. */
  private loadSequence = 0;

  readonly statusEntries = computed(() =>
    this.statuses.map((status): [string, number] => [status, this.summary().byStatus[status] ?? 0]));
  readonly departmentEntries = computed(() =>
    Object.entries(this.summary().byDepartment).sort((a, b) => b[1] - a[1]));
  readonly monthEntries = computed(() => Object.entries(this.summary().byMonth).map(([key, count]) => {
    const [year, month] = key.split('-');
    return { label: `${MONTH_NAMES[Number(month) - 1]} ${year}`, count };
  }));
  readonly maxMonthCount = computed(() => Math.max(1, ...this.monthEntries().map((entry) => entry.count)));

  ngOnInit(): void {
    this.filters.valueChanges.pipe(debounceTime(300), takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      if (this.filters.valid) this.applyFilters();
    });
    void this.api.listDepartments().then((items) => this.departments.set(items)).catch(() => undefined);
    void this.load();
  }

  get dateRangeInvalid(): boolean {
    const { fromDate, toDate } = this.filters.controls;
    return this.filters.hasError('dateRange') || fromDate.hasError('matStartDateInvalid') || toDate.hasError('matEndDateInvalid')
      || fromDate.hasError('matDatepickerParse') || toDate.hasError('matDatepickerParse');
  }

  resetFilters(): void {
    this.filters.reset({ search: '', department: '', status: '', ...currentMonth() });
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

  async load(): Promise<void> {
    if (this.filters.invalid) return;
    const sequence = ++this.loadSequence;
    this.loading.set(true);
    this.error.set('');
    const filters = this.currentFilters();
    try {
      const [report, summary] = await Promise.all([
        this.api.getReport({ ...filters, page: this.page, size: this.pageSize, sort: `${this.sort.active},${this.sort.direction}` }),
        this.api.getSummary({ fromDate: filters.fromDate, toDate: filters.toDate })
      ]);
      if (sequence !== this.loadSequence) return;
      this.employees.set(report.items);
      this.totalElements.set(report.totalElements);
      this.summary.set(summary);
    } catch (error: unknown) {
      if (sequence !== this.loadSequence) return;
      this.error.set(apiErrorMessage(error, 'Could not load report data.'));
    } finally {
      if (sequence === this.loadSequence) this.loading.set(false);
    }
  }

  /** UC-RPT-02/03: exports every record matching the current filters, not just the visible page. */
  async export(format: 'excel' | 'pdf'): Promise<void> {
    if (this.filters.invalid) return;
    this.exporting.set(format);
    try {
      const content = await this.api.exportReport(format, this.currentFilters());
      const url = URL.createObjectURL(content);
      const link = document.createElement('a');
      link.href = url;
      link.download = `employee-report-${toIsoDate(new Date())}.${format === 'excel' ? 'xlsx' : 'pdf'}`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      // Revoking immediately can cancel the download in Firefox and Safari.
      setTimeout(() => URL.revokeObjectURL(url), 30_000);
      this.notify.success(`${format === 'excel' ? 'Excel' : 'PDF'} report downloaded.`);
    } catch (error: unknown) {
      this.notify.error(apiErrorMessage(error, `Could not export the ${format.toUpperCase()} report.`));
    } finally {
      this.exporting.set(null);
    }
  }

  private currentFilters(): EmployeeFilters {
    const value = this.filters.getRawValue();
    return {
      search: (value.search ?? '').trim(),
      department: value.department ?? '',
      status: value.status ?? '',
      fromDate: toIsoDate(value.fromDate ?? null),
      toDate: toIsoDate(value.toDate ?? null)
    };
  }
}
