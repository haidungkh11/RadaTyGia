import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../../core/api-config';
import { Page } from '../admin/admin-api.service';

export type Basis = 'GAP' | 'POINT';

/** Server-computed Δ (decimal strings). */
export interface ServerDelta {
  change: string;
  bp: string;
  relativePercent: string | null;
  alert: boolean;
}

export interface GapCurveSummary {
  id: number;
  baseCurrency: 'USD';
  quoteCurrency: 'VND';
  dataDate: string;
  spotBuy: string;
  spotSell: string;
  createdTime: string;
  createdBy: string;
}

export interface GapRow {
  tenor: string;
  days: number;
  gapBuy: string;
  gapSell: string;
  pointBuy: string;
  pointSell: string;
  buyBasis: Basis;
  sellBasis: Basis;
  deltaBuy: ServerDelta | null;
  deltaSell: ServerDelta | null;
}

export interface GapCurveDetail {
  version: GapCurveSummary;
  previous: GapCurveSummary | null;
  effective: boolean;
  rows: GapRow[];
}

export interface GapRowInput {
  tenor: string;
  gapBuy: string | null;
  gapSell: string | null;
  pointBuy: string | null;
  pointSell: string | null;
  buyBasis: Basis;
  sellBasis: Basis;
}

export interface GapCurveDraftDto {
  dataDate: string | null;
  spotBuy: string | null;
  spotSell: string | null;
  rows: GapRowInput[];
}

export interface CreateGapCurveRequest {
  dataDate: string;
  spotBuy: string;
  spotSell: string;
  rows: GapRowInput[];
  basedOnVersionId: number | null;
}

export interface SpotSuggestion {
  dataDate: string;
  spotBuy: string;
  spotSell: string;
  source: 'COST_PRICE';
}

/** One data date of a tenor's daily series (last session of that day); Δ vs the previous data date. */
export interface GapSeriesPoint {
  dataDate: string;
  versionId: number;
  spotBuy: string;
  spotSell: string;
  gapBuy: string;
  gapSell: string;
  pointBuy: string;
  pointSell: string;
  deltaBuy: ServerDelta | null;
  deltaSell: ServerDelta | null;
}

export interface GapSeries {
  tenor: string;
  days: number;
  from: string;
  to: string;
  points: GapSeriesPoint[];
}

@Injectable({ providedIn: 'root' })
export class GapCurveApiService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL)}/gap-curves`;

  current(): Observable<{ current: GapCurveDetail | null }> {
    return this.http.get<{ current: GapCurveDetail | null }>(`${this.url}/current`);
  }

  history(page: number, size: number): Observable<Page<GapCurveSummary>> {
    return this.http.get<Page<GapCurveSummary>>(this.url, { params: new HttpParams().set('page', page).set('size', size) });
  }

  /** Daily series of one tenor over [from, to] (ISO dates, at most 366 days). */
  series(tenor: string, from: string, to: string): Observable<GapSeries> {
    const params = new HttpParams().set('tenor', tenor).set('from', from).set('to', to);
    return this.http.get<GapSeries>(`${this.url}/series`, { params });
  }

  get(id: number): Observable<GapCurveDetail> {
    return this.http.get<GapCurveDetail>(`${this.url}/${id}`);
  }

  create(body: CreateGapCurveRequest): Observable<GapCurveDetail> {
    return this.http.post<GapCurveDetail>(this.url, body);
  }

  importFile(file: File): Observable<GapCurveDraftDto> {
    const form = new FormData();
    form.append('file', file, file.name);
    return this.http.post<GapCurveDraftDto>(`${this.url}/import`, form);
  }

  template(): Observable<Blob> {
    return this.http.get(`${this.url}/template`, { responseType: 'blob' });
  }

  spotSuggestion(date: string): Observable<SpotSuggestion> {
    return this.http.get<SpotSuggestion>(`${this.url}/spot-suggestion`, { params: new HttpParams().set('date', date) });
  }
}
