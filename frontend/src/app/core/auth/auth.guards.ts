import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { Permission, Role } from './auth.models';
import { AuthService } from './auth.service';

// Guards are UX only. Every protected operation is authorized again by the backend.

/** Unauthenticated users go to /login; after signing in they always land on /dashboard. */
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.isAuthenticated() ? true : inject(Router).createUrlTree(['/login']);
};

export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.isAuthenticated() ? inject(Router).createUrlTree(['/dashboard']) : true;
};

export function roleGuard(...roles: Role[]): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    return auth.hasRole(...roles) ? true : inject(Router).createUrlTree(['/dashboard']);
  };
}

export function permissionGuard(permission: Permission): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    return auth.can(permission) ? true : inject(Router).createUrlTree(['/dashboard']);
  };
}
