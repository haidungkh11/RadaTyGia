import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../../core/api-config';
import { DecimalString } from '../../shared/decimal-string';
import { Page } from '../admin/admin-api.service';

export type Direction = 'PAY' | 'RECEIVE';
export type ObligationType = 'UPAS' | 'IL' | 'ELC' | 'DP' | 'DA' | 'TTR' | 'HD';
export type PrincipalMode = 'BULLET' | 'AMORTIZING';

export const DIRECTION_LABELS: Readonly<Record<Direction, string>> = {
  PAY: 'Phải trả · Khách hàng mua kỳ hạn',
  RECEIVE: 'Phải thu · Khách hàng bán kỳ hạn',
};
export const OBLIGATION_TYPE_LABELS: Readonly<Record<ObligationType, string>> = {
  UPAS: 'UPAS L/C',
  IL: 'L/C nhập',
  ELC: 'L/C xuất',
  DP: 'D/P',
  DA: 'D/A',
  TTR: 'TTr',
  HD: 'Hợp đồng',
};
export const PRINCIPAL_MODE_LABELS: Readonly<Record<PrincipalMode, string>> = {
  BULLET: 'Gốc cuối kỳ',
  AMORTIZING: 'Gốc đều mỗi kỳ',
};

/** Decimal patterns mirroring backend `customer.dto.Decimals`. */
export const AMOUNT_PATTERN = /^\d{1,17}(\.\d{1,2})?$/;
export const RATE_PATTERN = /^\d{1,13}(\.\d{1,6})?$/;
export const PCT_PATTERN = /^\d{1,5}(\.\d{1,4})?$/;

/** Strips grouping commas / spaces users may paste ("1,024,500.5" → "1024500.5"). Never converts to number. */
export function normalizeDecimalInput(value: string | null | undefined): string {
  return (value ?? '').trim().replace(/[\s,]/g, '');
}

export interface Customer {
  id: number;
  cif: string;
  name: string;
  segment: string;
  branchId: number;
  branchCode: string;
  branchName: string;
  primaryRmId: number | null;
  primaryRmUsername: string | null;
  primaryRmName: string | null;
  mainRevenueCurrency: string;
  usdLoanEligible: boolean;
  derivativeLimitUsd: DecimalString;
  fxLoanLimitUsd: DecimalString | null;
  modifiedTime: string;
  modifiedBy: string;
  version: number;
}

export interface CustomerRequest {
  cif: string;
  name: string;
  segment: string;
  branchId: number;
  primaryRmId: number | null;
  mainRevenueCurrency: string;
  usdLoanEligible: boolean;
  derivativeLimitUsd: string;
  fxLoanLimitUsd: string | null;
  version?: number;
}

export interface RmOption {
  id: number;
  username: string;
  fullName: string;
}

export interface Obligation {
  id: number;
  customerId: number;
  code: string;
  type: ObligationType;
  direction: Direction;
  currency: string;
  amount: DecimalString;
  /** Nghĩa vụ A (UPAS includes interest). */
  obligation: DecimalString;
  issueDate: string;
  paymentDate: string;
  upasRatePct: DecimalString | null;
  financedDays: number | null;
  linkedContract: string | null;
  counterparty: string | null;
  issueRate: DecimalString | null;
  issueForwardRate: DecimalString | null;
  planRate: DecimalString | null;
  version: number;
}

export interface ObligationRequest {
  code: string;
  type: ObligationType;
  direction: Direction;
  currency: string;
  amount: string;
  issueDate: string;
  paymentDate: string;
  upasRatePct: string | null;
  financedDays: number | null;
  linkedContract: string | null;
  counterparty: string | null;
  issueRate: string | null;
  issueForwardRate: string | null;
  planRate: string | null;
  version?: number;
}

export interface Loan {
  id: number;
  customerId: number;
  contractCode: string;
  currency: string;
  outstanding: DecimalString;
  ratePct: DecimalString;
  dayBasis: number;
  disbursementDate: string;
  maturityDate: string;
  interestPeriodMonths: number;
  principalMode: PrincipalMode;
  version: number;
}

export type LoanRequest = Omit<Loan, 'id' | 'customerId' | 'version'> & { version?: number };

export interface ForecastNeed {
  id: number;
  code: string;
  direction: Direction;
  currency: string;
  amountPerPeriod: DecimalString;
  paymentDay: number;
  startMonth: string;
  periods: number;
  frequencyMonths: number;
  certaintyPct: DecimalString;
  description: string | null;
  declaredDate: string | null;
}

export interface FxDeal {
  id: number;
  dealNo: string;
  product: string;
  customerSide: 'BUY' | 'SELL';
  currency: string;
  amount: DecimalString;
  rate: DecimalString | null;
  tradeDate: string;
  valueDate: string;
  obligationRef: string | null;
}

/** HTTP access for customers and their source data. The backend scopes every call by the user's branch. */
@Injectable({ providedIn: 'root' })
export class CustomerApiService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  search(q: string, branchId: number | null, page: number, size: number): Observable<Page<Customer>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (q.trim()) {
      params = params.set('q', q.trim());
    }
    if (branchId !== null) {
      params = params.set('branchId', branchId);
    }
    return this.http.get<Page<Customer>>(`${this.base}/customers`, { params });
  }

  get(id: number): Observable<Customer> {
    return this.http.get<Customer>(`${this.base}/customers/${id}`);
  }

  rmOptions(branchId: number): Observable<RmOption[]> {
    return this.http.get<RmOption[]>(`${this.base}/customers/rm-options`, { params: { branchId } });
  }

  create(body: CustomerRequest): Observable<Customer> {
    return this.http.post<Customer>(`${this.base}/customers`, body);
  }

  update(id: number, body: CustomerRequest): Observable<Customer> {
    return this.http.put<Customer>(`${this.base}/customers/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/customers/${id}`);
  }

  obligations(customerId: number): Observable<Obligation[]> {
    return this.http.get<Obligation[]>(`${this.base}/customers/${customerId}/obligations`);
  }

  createObligation(customerId: number, body: ObligationRequest): Observable<Obligation> {
    return this.http.post<Obligation>(`${this.base}/customers/${customerId}/obligations`, body);
  }

  updateObligation(id: number, body: ObligationRequest): Observable<Obligation> {
    return this.http.put<Obligation>(`${this.base}/obligations/${id}`, body);
  }

  deleteObligation(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/obligations/${id}`);
  }

  loans(customerId: number): Observable<Loan[]> {
    return this.http.get<Loan[]>(`${this.base}/customers/${customerId}/loans`);
  }

  createLoan(customerId: number, body: LoanRequest): Observable<Loan> {
    return this.http.post<Loan>(`${this.base}/customers/${customerId}/loans`, body);
  }

  updateLoan(id: number, body: LoanRequest): Observable<Loan> {
    return this.http.put<Loan>(`${this.base}/loans/${id}`, body);
  }

  deleteLoan(id: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/loans/${id}`);
  }

  forecastNeeds(customerId: number): Observable<ForecastNeed[]> {
    return this.http.get<ForecastNeed[]>(`${this.base}/customers/${customerId}/forecast-needs`);
  }

  deals(customerId: number): Observable<FxDeal[]> {
    return this.http.get<FxDeal[]>(`${this.base}/customers/${customerId}/deals`);
  }
}
