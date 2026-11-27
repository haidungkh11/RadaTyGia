import { HttpErrorResponse } from '@angular/common/http';

export interface ApiFieldError {
  field: string;
  message: string;
}

/** Normalized view of a backend RFC 9457 Problem Details error. */
export interface ApiError {
  status: number;
  code: string;
  detail: string;
  correlationId?: string;
  errors?: ApiFieldError[];
}

const FALLBACK_DETAIL = 'Đã xảy ra lỗi. Vui lòng thử lại sau.';

/** Converts any HTTP failure into an {@link ApiError}; never surfaces raw server text that is not Problem Details. */
export function toApiError(error: HttpErrorResponse): ApiError {
  const body: unknown = error.error;
  if (error.status === 0) {
    return { status: 0, code: 'NETWORK_ERROR', detail: 'Không kết nối được tới máy chủ.' };
  }
  if (isRecord(body)) {
    const result: ApiError = {
      status: error.status,
      code: typeof body['code'] === 'string' ? body['code'] : 'UNKNOWN_ERROR',
      detail: typeof body['detail'] === 'string' ? body['detail'] : FALLBACK_DETAIL,
      correlationId: typeof body['correlationId'] === 'string' ? body['correlationId'] : undefined,
    };
    const errors = parseFieldErrors(body['errors']);
    if (errors.length > 0) {
      result.errors = errors;
    }
    return result;
  }
  return { status: error.status, code: 'UNKNOWN_ERROR', detail: FALLBACK_DETAIL };
}

function parseFieldErrors(value: unknown): ApiFieldError[] {
  if (!Array.isArray(value)) {
    return [];
  }
  return value.filter(
    (e): e is ApiFieldError =>
      isRecord(e) && typeof e['field'] === 'string' && typeof e['message'] === 'string',
  );
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}
