import { catchError, map, Observable, of, startWith } from 'rxjs';

export type Loadable<T> = { status: 'loading' } | { status: 'ok'; value: T } | { status: 'error' };

/** Wraps a request as loading → ok | error (errors never propagate to the template). */
export function loadable<T>(source: Observable<T>): Observable<Loadable<T>> {
  return source.pipe(
    map((value): Loadable<T> => ({ status: 'ok', value })),
    catchError(() => of<Loadable<T>>({ status: 'error' })),
    startWith<Loadable<T>>({ status: 'loading' }),
  );
}

export function valueOf<T>(state: Loadable<T> | null | undefined): T | undefined {
  return state?.status === 'ok' ? state.value : undefined;
}
