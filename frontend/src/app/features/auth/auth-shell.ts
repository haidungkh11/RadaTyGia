import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { BrandLogo } from '../../shared/brand-logo';

/** Shared split-screen layout for login/register: brand panel (left) + form card (right). */
@Component({
  selector: 'app-auth-shell',
  imports: [BrandLogo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './auth-shell.scss',
  template: `
    <div class="auth-page">
      <aside class="auth-hero" aria-hidden="true">
        <span class="orb orb-1"></span>
        <span class="orb orb-2"></span>
        <span class="orb orb-3"></span>
        <div class="hero-content">
          <app-brand-logo class="hero-logo" />
          <h2 class="hero-title">Theo dõi tỷ giá ngoại tệ<br />rõ ràng, minh bạch</h2>
          <p class="hero-sub">Một nơi để theo dõi tỷ giá và quản lý bảng giá vốn ngoại tệ của ngân hàng.</p>
          <ul class="hero-features">
            <li><i class="ti ti-chart-dots-3"></i> Dashboard tỷ giá trực quan</li>
            <li><i class="ti ti-report-money"></i> Bảng giá vốn mua / bán theo ngày</li>
            <li><i class="ti ti-history"></i> Nhật ký thao tác minh bạch</li>
            <li><i class="ti ti-shield-lock"></i> Phân quyền TSC · CN · KH</li>
          </ul>
          <div class="hero-card">
            <div class="radar">
              <span class="ring r1"></span>
              <span class="ring r2"></span>
              <span class="ring r3"></span>
              <span class="sweep"></span>
              <span class="dot"></span>
            </div>
            <div>
              <div class="hero-card-title">Tỷ giá tham khảo</div>
              <div class="hero-card-sub">Không phải giá giao dịch</div>
            </div>
          </div>
        </div>
      </aside>

      <main class="auth-side">
        <div class="card auth-card">
          <div class="card-body">
            <div class="d-flex justify-content-center mb-3">
              <app-brand-logo />
            </div>
            <div class="text-center mb-4">
              <h2 class="text-secondary fw-bold mb-1">{{ title() }}</h2>
              <p class="text-muted mb-0">{{ subtitle() }}</p>
            </div>
            <ng-content />
          </div>
        </div>
      </main>
    </div>
  `,
})
export class AuthShell {
  readonly title = input.required<string>();
  readonly subtitle = input('');
}
