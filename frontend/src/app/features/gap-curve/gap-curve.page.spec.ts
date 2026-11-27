import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AuthResponse } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { GapCurvePage } from './gap-curve.page';

describe('GapCurvePage — direct entry (method 1)', () => {
  let backend: HttpTestingController;

  async function setup() {
    await TestBed.configureTestingModule({
      imports: [GapCurvePage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('u', 'p').subscribe();
    const res: AuthResponse = {
      accessToken: 't',
      tokenType: 'Bearer',
      expiresIn: 900,
      // No COST_PRICE_VIEW → no spot-suggestion request.
      user: { id: 1, username: 'u', email: '', fullName: 'U', role: 'RM', status: 'ACTIVE', createdAt: '', permissions: ['GAP_CURVE_VIEW', 'GAP_CURVE_MANAGE'] },
    };
    backend.expectOne('/api/v1/auth/login').flush(res);
    const fixture = TestBed.createComponent(GapCurvePage);
    fixture.detectChanges();
    backend.expectOne('/api/v1/gap-curves/current').flush({ current: null });
    await fixture.whenStable();
    return fixture;
  }

  function type(el: HTMLElement, selector: string, value: string): void {
    const input = el.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  afterEach(() => backend.verify());

  it('starts with an empty editable table and no red cells', async () => {
    const fixture = await setup();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('tbody tr').length).toBe(10);
    expect(el.querySelectorAll('tbody input.is-invalid').length).toBe(0);
    expect(el.textContent).toContain('Cách 1 — nhập trực tiếp');
  });

  it('typing spot and a gap derives the points; malformed input turns red immediately', async () => {
    const fixture = await setup();
    const el = fixture.nativeElement as HTMLElement;
    type(el, '#gc-spot-buy', '25733');
    type(el, 'input[aria-label="Gap mua 1Y"]', '2,25');
    await fixture.whenStable();
    expect(el.querySelector<HTMLInputElement>('input[aria-label="Điểm mua 1Y"]')!.value).toBe('579');
    type(el, 'input[aria-label="Gap mua ON"]', '1,23456');
    await fixture.whenStable();
    expect(el.querySelector('input[aria-label="Gap mua ON"]')!.classList).toContain('is-invalid');
  });

  it('flags missing cells only after pressing Cập nhật, then publishes a complete draft', async () => {
    const fixture = await setup();
    const el = fixture.nativeElement as HTMLElement;
    const updateButton = () => Array.from(el.querySelectorAll<HTMLButtonElement>('.card button')).find((b) => b.textContent?.includes('Cập nhật'))!;

    updateButton().click();
    await fixture.whenStable();
    expect(el.querySelectorAll('tbody input.is-invalid').length).toBe(20);
    expect(el.textContent).toContain('Chưa nhập Spot mua và Spot bán');
    expect(el.querySelector('#gc-spot-buy')!.classList).toContain('is-invalid');
    expect(document.activeElement?.id).toBe('gc-spot-buy');

    type(el, '#gc-spot-buy', '25733');
    type(el, '#gc-spot-sell', '25740');
    for (const tenor of ['ON', '1W', '2W', '3W', '1M', '2M', '3M', '6M', '9M', '1Y']) {
      type(el, `input[aria-label="Gap mua ${tenor}"]`, '1,6');
      type(el, `input[aria-label="Gap bán ${tenor}"]`, '2');
    }
    type(el, 'input[aria-label="Điểm bán 3W"]', '33');
    await fixture.whenStable();
    expect(el.querySelectorAll('tbody input.is-invalid').length).toBe(0);

    updateButton().click();
    await fixture.whenStable();
    const confirm = Array.from(el.querySelectorAll<HTMLButtonElement>('dialog button.btn-secondary')).find((b) => b.textContent?.includes('Cập nhật'))!;
    confirm.click();
    const req = backend.expectOne('/api/v1/gap-curves');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.basedOnVersionId).toBeNull();
    expect(req.request.body.spotBuy).toBe('25733');
    expect(req.request.body.rows[3]).toMatchObject({ tenor: '3W', pointSell: '33', sellBasis: 'POINT', gapBuy: '1.6' });
  });
});
