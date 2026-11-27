import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Radar Tỷ Giá logo: a radar sweep mark in the theme's primary → secondary gradient. */
@Component({
  selector: 'app-brand-logo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="brand-logo">
      <svg class="brand-mark" viewBox="0 0 40 40" aria-hidden="true" focusable="false">
        <defs>
          <linearGradient [attr.id]="gradientId" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#2196f3" />
            <stop offset="1" stop-color="#673ab7" />
          </linearGradient>
        </defs>
        <rect width="40" height="40" rx="10" [attr.fill]="'url(#' + gradientId + ')'" />
        <circle cx="20" cy="20" r="12" fill="none" stroke="#fff" stroke-opacity=".45" stroke-width="1.5" />
        <circle cx="20" cy="20" r="6.5" fill="none" stroke="#fff" stroke-opacity=".7" stroke-width="1.5" />
        <path d="M20 20 L31 13 A12 12 0 0 1 32 20 Z" fill="#fff" fill-opacity=".85" />
        <circle cx="20" cy="20" r="2" fill="#fff" />
        <circle cx="27" cy="15.5" r="1.6" fill="#ffc107" />
      </svg>
      @if (showText()) {
        <span class="brand-text">
          Radar Tỷ Giá
          <small>FX Monitor</small>
        </span>
      }
    </span>
  `,
})
export class BrandLogo {
  readonly showText = input(true);
  private static seq = 0;
  protected readonly gradientId = `brand-grad-${++BrandLogo.seq}`;
}
