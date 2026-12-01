import { Routes } from '@angular/router';
import { adminGuard, authGuard, loginGuard } from './core/auth.guard';
import { AppShellComponent } from './layout/app-shell.component';
import { LoginComponent } from './features/login/login.component';

export const routes: Routes = [
	{ path: 'login', component: LoginComponent, canActivate: [loginGuard] },
	{
		path: '',
		component: AppShellComponent,
		canActivateChild: [authGuard],
		children: [
			{ path: '', pathMatch: 'full', redirectTo: 'employees' },
			{
				path: 'employees',
				loadComponent: () => import('./features/employees/employees.component').then((m) => m.EmployeesComponent)
			},
			{
				path: 'reports',
				canActivate: [adminGuard],
				loadComponent: () => import('./features/reports/reports.component').then((m) => m.ReportsComponent)
			}
		]
	},
	{ path: '**', redirectTo: 'employees' }
];
