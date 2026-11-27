import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { catchError, finalize, firstValueFrom, map, Observable, of, shareReplay, tap } from 'rxjs';

import { API_BASE_URL } from '../api-config';
import { AuthResponse, CurrentUser, HEAD_OFFICE_ROLES, Permission, RegisterRequest, Role } from './auth.models';

/**
 * Holds the session. The access token lives only in memory (never localStorage); the refresh token is an
 * HttpOnly cookie managed by the browser and scoped to /api/v1/auth, so page reloads restore the session via
 * {@link restoreSession}.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${inject(API_BASE_URL)}/auth`;

  private readonly token = signal<string | null>(null);
  private readonly currentUser = signal<CurrentUser | null>(null);
  private refreshInFlight$: Observable<string> | null = null;

  readonly user = this.currentUser.asReadonly();
  readonly isAuthenticated = computed(() => this.currentUser() !== null);

  get accessToken(): string | null {
    return this.token();
  }

  isAuthUrl(url: string): boolean {
    return url.startsWith(this.baseUrl);
  }

  hasRole(...roles: Role[]): boolean {
    const user = this.currentUser();
    return user !== null && roles.includes(user.role);
  }

  /** TSC_NHAP or TSC_DUYET (head office). */
  isHeadOffice(): boolean {
    return this.hasRole(...HEAD_OFFICE_ROLES);
  }

  /** True if the user holds the permission (UX only; the backend re-checks every request). */
  can(permission: Permission): boolean {
    return this.currentUser()?.permissions.includes(permission) ?? false;
  }

  /** Replaces the cached user after a profile update. */
  setCurrentUser(user: CurrentUser): void {
    this.currentUser.set(user);
  }

  login(username: string, password: string): Observable<CurrentUser> {
    return this.http.post<AuthResponse>(`${this.baseUrl}/login`, { username, password }).pipe(
      tap((res) => this.applySession(res)),
      map((res) => res.user),
    );
  }

  register(request: RegisterRequest): Observable<CurrentUser> {
    return this.http.post<CurrentUser>(`${this.baseUrl}/register`, request);
  }

  /** Exchanges the refresh cookie for a new access token. Concurrent callers share one request. */
  refresh(): Observable<string> {
    this.refreshInFlight$ ??= this.http.post<AuthResponse>(`${this.baseUrl}/refresh`, null).pipe(
      tap((res) => this.applySession(res)),
      map((res) => res.accessToken),
      catchError((err: unknown) => {
        this.clearSession();
        throw err;
      }),
      finalize(() => (this.refreshInFlight$ = null)),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.refreshInFlight$;
  }

  /** Called once at startup; a missing/expired refresh cookie simply leaves the user logged out. */
  restoreSession(): Promise<void> {
    return firstValueFrom(
      this.refresh().pipe(
        map(() => undefined),
        catchError(() => of(undefined)),
      ),
    );
  }

  logout(): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/logout`, null).pipe(
      catchError(() => of(undefined)),
      finalize(() => this.clearSession()),
    );
  }

  clearSession(): void {
    this.token.set(null);
    this.currentUser.set(null);
  }

  private applySession(res: AuthResponse): void {
    this.token.set(res.accessToken);
    this.currentUser.set(res.user);
  }
}
