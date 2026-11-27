import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { formatDecimalVi } from '../../shared/decimal-string';

export interface DeltaLike {
  change: string;
  bp: string;
  relativePercent: string | null;
  alert: boolean;
}

function signed(value: string): string {
  const v = formatDecimalVi(value);
  return value.startsWith('-') ? v : `+${v}`;
}

function isZero(value: string): boolean {
  return /^-?0+(\.0+)?$/.test(value);
}

/** Δ gap cell: "+0,05" (%/năm) and below "+5 bp · +3,1%"; red from 30 bp; "không đổi" when unchanged. */
@Component({
  selector: 'app-delta-cell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (delta(); as d) {
      @if (unchanged()) {
        <span class="text-muted">không đổi</span>
      } @else {
        <div [class.delta-alert]="d.alert" [title]="d.alert ? 'Thay đổi từ 30 bp trở lên' : ''">
          {{ change() }}
          <div class="small" [class.text-muted]="!d.alert">{{ detail() }}</div>
        </div>
      }
    } @else {
      <span class="text-muted">—</span>
    }
  `,
})
export class DeltaCell {
  readonly delta = input<DeltaLike | null>(null);

  protected readonly unchanged = computed(() => {
    const d = this.delta();
    return !!d && isZero(d.change);
  });
  protected readonly change = computed(() => {
    const d = this.delta();
    return d ? signed(d.change) : '';
  });
  protected readonly detail = computed(() => {
    const d = this.delta();
    if (!d) {
      return '';
    }
    const rel = d.relativePercent === null ? '' : ` · ${signed(d.relativePercent)}%`;
    return `${signed(d.bp)} bp${rel}`;
  });
}
