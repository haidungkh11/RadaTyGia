import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../../core/api-config';
import { DecimalString } from '../../shared/decimal-string';
import { Page } from '../admin/admin-api.service';

/** Mirrors backend `CostPriceResponse`. Prices are decimal strings — never parse into number. */
export interface CostPrice {
  id: number;
  baseCurrency: string;
  quoteCurrency: 'VND';
  /** Calendar date "YYYY-MM-DD" (no time zone). */
  dataDate: string;
  bankBuyPrice: DecimalString;
  bankSellPrice: DecimalString;
  createdTime: string;
  createdBy: string;
  modifiedTime: string;
  modifiedBy: string;
  version: number;
}

export interface CostPriceRequest {
  baseCurrency: string;
  dataDate: string;
  bankBuyPrice: string;
  bankSellPrice: string;
  /** Required on update (optimistic locking). */
  version?: number;
}

export interface CostPriceQuery {
  baseCurrency?: string;
  from?: string;
  to?: string;
  page: number;
  size: number;
}

@Injectable({ providedIn: 'root' })
export class CostPriceApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL)}/cost-prices`;

  search(q: CostPriceQuery): Observable<Page<CostPrice>> {
    let params = new HttpParams().set('page', q.page).set('size', q.size);
    if (q.baseCurrency) {
      params = params.set('baseCurrency', q.baseCurrency);
    }
    if (q.from) {
      params = params.set('from', q.from);
    }
    if (q.to) {
      params = params.set('to', q.to);
    }
    return this.http.get<Page<CostPrice>>(this.url, { params });
  }

  /** Base currencies that already have cost prices, A→Z. */
  currencies(): Observable<string[]> {
    return this.http.get<string[]>(`${this.url}/currencies`);
  }

  create(body: CostPriceRequest): Observable<CostPrice> {
    return this.http.post<CostPrice>(this.url, body);
  }

  update(id: number, body: CostPriceRequest): Observable<CostPrice> {
    return this.http.put<CostPrice>(`${this.url}/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  deleteMany(ids: number[]): Observable<{ deleted: number }> {
    return this.http.post<{ deleted: number }>(`${this.url}/bulk-delete`, { ids });
  }
}
