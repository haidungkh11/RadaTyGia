import { InjectionToken } from '@angular/core';

/**
 * Base path of the backend REST API. Relative so the SPA works behind the same-origin reverse proxy
 * (nginx in Docker, `proxy.conf.json` in `ng serve`). Never put secrets or provider keys in browser code.
 */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => '/api/v1',
});
