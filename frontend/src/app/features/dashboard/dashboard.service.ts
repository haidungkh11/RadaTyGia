import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

import { API_BASE_URL } from '../../core/api-config';

export interface AppInfo {
  name: string;
}

interface PageMeta {
  totalItems: number;
}

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  getInfo(): Observable<AppInfo> {
    return this.http.get<AppInfo>(`${this.baseUrl}/info`);
  }

  /** Total number of user accounts. TSC only (the backend returns 403 for other roles). */
  countUsers(): Observable<number> {
    const params = new HttpParams().set('page', 0).set('size', 1);
    return this.http
      .get<PageMeta>(`${this.baseUrl}/users`, { params })
      .pipe(map((page) => page.totalItems));
  }
}
