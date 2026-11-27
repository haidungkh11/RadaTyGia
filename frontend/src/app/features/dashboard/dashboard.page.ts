import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { map, of } from 'rxjs';

import { ROLE_LABELS } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { DailyCharts } from './daily-charts';
import { DashboardService } from './dashboard.service';
import { Loadable, loadable, valueOf } from './loadable';

@Component({
  selector: 'app-dashboard-page',
  imports: [DatePipe, DailyCharts],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './dashboard.page.html',
})
export class DashboardPage {
  private readonly auth = inject(AuthService);
  private readonly service = inject(DashboardService);

  protected readonly user = this.auth.user;
  protected readonly roleLabel = computed(() => {
    const u = this.user();
    return u ? ROLE_LABELS[u.role] : '';
  });

  protected readonly info = toSignal(loadable(this.service.getInfo().pipe(map((i) => i.name))), {
    requireSync: true,
  });

  /** Only requested with USER_VIEW; other users never call the admin endpoint. */
  protected readonly userCount = toSignal(
    this.auth.can('USER_VIEW') ? loadable(this.service.countUsers()) : of<Loadable<number> | null>(null),
    { requireSync: true },
  );

  protected readonly projectName = computed(() => valueOf(this.info()) ?? '');
  protected readonly userTotal = computed(() => {
    const count = this.userCount();
    return count ? valueOf(count) : undefined;
  });

  /** Daily charts need at least one of the two data permissions (KH has neither by default). */
  protected readonly showCharts = this.auth.can('COST_PRICE_VIEW') || this.auth.can('GAP_CURVE_VIEW');
}
