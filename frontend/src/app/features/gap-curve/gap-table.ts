import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { formatDecimalVi } from '../../shared/decimal-string';
import { DeltaCell } from './delta-cell';
import { GapRow } from './gap-curve-api.service';

/** Read-only gap curve table (saved sessions); the entered value of each side is bold, derived ones muted. */
@Component({
  selector: 'app-gap-table',
  imports: [DeltaCell],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="table-responsive gap-table">
      <table class="table align-middle mb-0">
        <thead>
          <tr>
            <th scope="col">Kỳ hạn</th>
            <th scope="col" class="text-end">Số ngày</th>
            <th scope="col" class="text-end">Gap mua %/năm</th>
            <th scope="col" class="text-end">Gap bán %/năm</th>
            <th scope="col" class="text-end">Điểm mua (VND)</th>
            <th scope="col" class="text-end">Điểm bán (VND)</th>
            <th scope="col">Δ gap mua*</th>
            <th scope="col">Δ gap bán*</th>
          </tr>
        </thead>
        <tbody>
          @for (r of rows(); track r.tenor) {
            <tr>
              <th scope="row">{{ r.tenor }}</th>
              <td class="text-end">{{ r.days }}</td>
              <td class="text-end" [class.entered]="r.buyBasis === 'GAP'">{{ fmt(r.gapBuy) }}</td>
              <td class="text-end" [class.entered]="r.sellBasis === 'GAP'">{{ fmt(r.gapSell) }}</td>
              <td class="text-end" [class.entered]="r.buyBasis === 'POINT'">{{ fmt(r.pointBuy) }}</td>
              <td class="text-end" [class.entered]="r.sellBasis === 'POINT'">{{ fmt(r.pointSell) }}</td>
              <td><app-delta-cell [delta]="r.deltaBuy" /></td>
              <td><app-delta-cell [delta]="r.deltaSell" /></td>
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class GapTable {
  readonly rows = input.required<GapRow[]>();
  protected readonly fmt = formatDecimalVi;
}
