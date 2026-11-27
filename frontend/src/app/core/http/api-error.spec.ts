import { HttpErrorResponse } from '@angular/common/http';
import { toApiError } from './api-error';

describe('toApiError', () => {
  it('maps a Problem Details body', () => {
    const err = new HttpErrorResponse({
      status: 404,
      error: { code: 'NOT_FOUND', detail: 'No such pair', correlationId: 'abc-12345' },
    });
    expect(toApiError(err)).toEqual({
      status: 404,
      code: 'NOT_FOUND',
      detail: 'No such pair',
      correlationId: 'abc-12345',
    });
  });

  it('does not surface non-JSON server text', () => {
    const err = new HttpErrorResponse({ status: 502, error: '<html>nginx internal host</html>' });
    const result = toApiError(err);
    expect(result.code).toBe('UNKNOWN_ERROR');
    expect(result.detail).not.toContain('nginx');
  });

  it('maps network failures', () => {
    expect(toApiError(new HttpErrorResponse({ status: 0 })).code).toBe('NETWORK_ERROR');
  });
});
