import { ChangeDetectionStrategy, Component, computed, ElementRef, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';

import { BrandLogo } from '../../shared/brand-logo';
import { ToastContainer } from '../../shared/ui/toast';
import { ROLE_LABELS } from '../auth/auth.models';
import { AuthService } from '../auth/auth.service';
import { navigationFor } from './navigation';

/** Authenticated shell in the Berry layout: fixed header, collapsible sidebar, content area, footer. */
@Component({
  selector: 'app-admin-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, BrandLogo, ToastContainer],
  templateUrl: './admin-layout.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:click)': 'onDocumentClick($event)',
    '(document:keydown.escape)': 'closeAll()',
  },
})
export class AdminLayout {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly user = this.auth.user;
  protected readonly collapsed = signal(false);
  protected readonly mobileOpen = signal(false);
  protected readonly profileOpen = signal(false);
  protected readonly year = new Date().getFullYear();

  protected readonly navigation = computed(() => navigationFor(this.user()));
  protected readonly roleLabel = computed(() => {
    const u = this.user();
    return u ? ROLE_LABELS[u.role] : '';
  });
  protected readonly initials = computed(() => initialsOf(this.user()?.fullName ?? ''));
  protected readonly greeting = computed(() => greetingFor(new Date().getHours()));

  constructor() {
    // Close the mobile menu after navigating.
    this.router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => this.closeAll());
  }

  protected toggleCollapsed(): void {
    this.collapsed.update((v) => !v);
  }

  protected toggleMobile(): void {
    this.mobileOpen.update((v) => !v);
  }

  protected toggleProfile(event: Event): void {
    event.stopPropagation();
    this.profileOpen.update((v) => !v);
  }

  protected closeAll(): void {
    this.mobileOpen.set(false);
    this.profileOpen.set(false);
  }

  protected onDocumentClick(event: MouseEvent): void {
    const menu = this.host.nativeElement.querySelector('.header-user-profile');
    if (this.profileOpen() && menu && !menu.contains(event.target as Node)) {
      this.profileOpen.set(false);
    }
  }

  protected logout(): void {
    this.profileOpen.set(false);
    this.auth.logout().subscribe({ complete: () => void this.router.navigate(['/login']) });
  }
}

export function initialsOf(fullName: string): string {
  const parts = fullName.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) {
    return '?';
  }
  const first = parts[0][0];
  const last = parts.length > 1 ? parts[parts.length - 1][0] : '';
  return (first + last).toUpperCase();
}

export function greetingFor(hour: number): string {
  if (hour < 11) {
    return 'Chào buổi sáng';
  }
  if (hour < 14) {
    return 'Chào buổi trưa';
  }
  if (hour < 18) {
    return 'Chào buổi chiều';
  }
  return 'Chào buổi tối';
}
