import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { authInterceptor } from './auth.interceptor';
import { AuthResponse } from './auth.models';
import { AuthService } from './auth.service';

const authResponse = (token: string): AuthResponse => ({
  accessToken: token,
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 7, username: 'kh1', email: 'kh1@x.test', fullName: 'KH', role: 'KH', status: 'ACTIVE', createdAt: '', permissions: ['DASHBOARD_VIEW'] },
});

describe('AuthService + authInterceptor', () => {
  let auth: AuthService;
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'login', children: [] }]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('keeps the session in memory after login and attaches the bearer token', () => {
    auth.login('kh1', 'secret').subscribe();
    const loginReq = backend.expectOne('/api/v1/auth/login');
    expect(loginReq.request.headers.has('Authorization')).toBe(false);
    loginReq.flush(authResponse('token-1'));

    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.hasRole('KH')).toBe(true);
    expect(auth.hasRole('TSC_NHAP')).toBe(false);
    expect(auth.isHeadOffice()).toBe(false);
    expect(auth.can('DASHBOARD_VIEW')).toBe(true);
    expect(auth.can('USER_VIEW')).toBe(false);
    expect(localStorage.length).toBe(0);

    http.get('/api/v1/users/me').subscribe();
    expect(backend.expectOne('/api/v1/users/me').request.headers.get('Authorization')).toBe(
      'Bearer token-1',
    );
  });

  it('refreshes once on 401 and retries with the new token', () => {
    auth.login('kh1', 'secret').subscribe();
    backend.expectOne('/api/v1/auth/login').flush(authResponse('old'));

    let body: unknown;
    http.get('/api/v1/users/me').subscribe((b) => (body = b));
    backend.expectOne('/api/v1/users/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne('/api/v1/auth/refresh').flush(authResponse('new'));
    const retry = backend.expectOne('/api/v1/users/me');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer new');
    retry.flush({ ok: true });
    expect(body).toEqual({ ok: true });
  });

  it('clears the session when refresh fails', () => {
    auth.login('kh1', 'secret').subscribe();
    backend.expectOne('/api/v1/auth/login').flush(authResponse('old'));

    http.get('/api/v1/users/me').subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/users/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne('/api/v1/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(auth.isAuthenticated()).toBe(false);
  });

  it('restoreSession resolves logged-out when there is no refresh cookie', async () => {
    const restored = auth.restoreSession();
    backend.expectOne('/api/v1/auth/refresh').flush(null, { status: 401, statusText: 'Unauthorized' });
    await restored;
    expect(auth.isAuthenticated()).toBe(false);
  });
});
