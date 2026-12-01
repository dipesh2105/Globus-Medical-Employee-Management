import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom, timeout } from 'rxjs';

export type EmployeeStatus = 'Active' | 'On Leave' | 'Inactive';

export interface LoginResponse {
  token: string;
  expiresAt: string;
}

export interface Employee {
  id: number;
  name: string;
  department: string;
  email: string;
  phone: string | null;
  status: EmployeeStatus;
  createdAt: string;
}

export interface EmployeeDraft {
  name: string;
  department: string;
  email: string;
  phone: string;
  status: EmployeeStatus;
}

export interface EmployeePage {
  items: Employee[];
  page: number;
  size: number;
  totalElements: number;
}

export interface EmployeeFilters {
  page?: number;
  size?: number;
  sort?: string;
  search?: string;
  department?: string;
  status?: string;
  fromDate?: string;
  toDate?: string;
}

export interface ReportSummary {
  total: number;
  byStatus: Record<string, number>;
  byDepartment: Record<string, number>;
  /** Records created per month, keyed "yyyy-MM", oldest first. */
  byMonth: Record<string, number>;
}

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api';

  login(username: string, password: string): Promise<LoginResponse> {
    return firstValueFrom(this.http.post<LoginResponse>(`${this.baseUrl}/auth/login`, { username, password }));
  }

  /** Resolves when the API answers its health check within `timeoutMs`; rejects otherwise. */
  health(timeoutMs: number): Promise<unknown> {
    return firstValueFrom(this.http.get(`${this.baseUrl}/health`).pipe(timeout(timeoutMs)));
  }

  refreshToken(): Promise<LoginResponse> {
    return firstValueFrom(this.http.post<LoginResponse>(`${this.baseUrl}/auth/refresh`, {}));
  }

  listDepartments(): Promise<string[]> {
    return firstValueFrom(this.http.get<string[]>(`${this.baseUrl}/departments`));
  }

  listEmployees(filters: EmployeeFilters = {}): Promise<EmployeePage> {
    return firstValueFrom(this.http.get<EmployeePage>(`${this.baseUrl}/employees`, { params: this.toParams(filters) }));
  }

  createEmployee(employee: EmployeeDraft): Promise<Employee> {
    return firstValueFrom(this.http.post<Employee>(`${this.baseUrl}/employees`, employee));
  }

  updateEmployee(id: number, employee: EmployeeDraft): Promise<Employee> {
    return firstValueFrom(this.http.put<Employee>(`${this.baseUrl}/employees/${id}`, employee));
  }

  deleteEmployee(id: number): Promise<{ id: number; deleted: boolean }> {
    return firstValueFrom(this.http.delete<{ id: number; deleted: boolean }>(`${this.baseUrl}/employees/${id}`));
  }

  getReport(filters: EmployeeFilters = {}): Promise<EmployeePage> {
    return firstValueFrom(this.http.get<EmployeePage>(`${this.baseUrl}/reports/employees`, { params: this.toParams(filters) }));
  }

  getSummary(filters: Pick<EmployeeFilters, 'fromDate' | 'toDate'> = {}): Promise<ReportSummary> {
    return firstValueFrom(this.http.get<ReportSummary>(`${this.baseUrl}/reports/summary`, { params: this.toParams(filters) }));
  }

  exportReport(format: 'excel' | 'pdf', filters: EmployeeFilters = {}): Promise<Blob> {
    return firstValueFrom(this.http.get(`${this.baseUrl}/reports/employees/export/${format}`, {
      params: this.toParams(filters),
      responseType: 'blob'
    }));
  }

  private toParams(filters: EmployeeFilters): HttpParams {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return params;
  }
}