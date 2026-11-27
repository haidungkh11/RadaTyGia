import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { authGuard } from '../../core/auth/auth.guards';
import { AuthResponse } from '../../core/auth/auth.models';
import { LoginPage } from './login.page';

const response: AuthResponse = {
  accessToken: 't',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 1, username: 'admin', email: '', fullName: 'Admin', role: 'TSC_NHAP', status: 'ACTIVE', createdAt: '', permissions: ['DASHBOARD_VIEW', 'USER_VIEW'] },
};

describe('Login redirect', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'login', component: LoginPage },
          { path: 'dashboard', canActivate: [authGuard], children: [] },
          { path: 'admin/users', canActivate: [authGuard], children: [] },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
  });

  async function signIn(harness: RouterTestingHarness): Promise<void> {
    const el = harness.routeNativeElement!;
    const set = (id: string, v: string) => {
      const input = el.querySelector<HTMLInputElement>(`#${id}`)!;
      input.value = v;
      input.dispatchEvent(new Event('input'));
    };
    set('login-username', 'admin');
    set('login-password', '1');
    el.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    TestBed.inject(HttpTestingController).expectOne('/api/v1/auth/login').flush(response);
    await harness.fixture.whenStable();
  }

  it('always lands on /dashboard after signing in', async () => {
    const harness = await RouterTestingHarness.create('/login');
    await signIn(harness);
    expect(TestBed.inject(Router).url).toBe('/dashboard');
  });

  it('ignores a leftover returnUrl and still goes to /dashboard', async () => {
    const harness = await RouterTestingHarness.create('/login?returnUrl=%2Fadmin%2Fusers');
    await signIn(harness);
    expect(TestBed.inject(Router).url).toBe('/dashboard');
  });

  it('sends unauthenticated users to /login without a returnUrl', async () => {
    await RouterTestingHarness.create('/admin/users');
    expect(TestBed.inject(Router).url).toBe('/login');
  });
});
