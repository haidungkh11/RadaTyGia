import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { ApiFieldError, toApiError } from '../../core/http/api-error';
import { compareDecimal, GapDelta } from '../../shared/decimal-math';
import { formatDecimalVi, formatIsoDateVi } from '../../shared/decimal-string';
import { Modal } from '../../shared/ui/modal';
import { ToastService } from '../../shared/ui/toast';
import { DeltaCell } from './delta-cell';
import { GapCurveApiService, GapCurveDetail, SpotSuggestion } from './gap-curve-api.service';
import {
  cellInvalid,
  displayInput,
  Draft,
  draftDelta,
  draftErrors,
  draftFrom,
  draftFromImport,
  DraftRow,
  editCell,
  normalizeInput,
  recompute,
  Side,
  SPOT_PATTERN,
  spotUnusable,
  toRequestRows,
} from './gap-draft';
import { GapTable } from './gap-table';

@Component({
  selector: 'app-gap-curve-page',
  imports: [RouterLink, Modal, DeltaCell, GapTable],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './gap-curve.page.html',
})
export class GapCurvePage {
  private readonly api = inject(GapCurveApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly canManage = computed(() => this.auth.can('GAP_CURVE_MANAGE'));
  private readonly canSuggestSpot = computed(() => this.auth.can('GAP_CURVE_MANAGE') && this.auth.can('COST_PRICE_VIEW'));

  protected readonly fmt = formatDecimalVi;
  protected readonly fmtDate = formatIsoDateVi;
  protected readonly display = displayInput;

  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly effective = signal<GapCurveDetail | null>(null);
  protected readonly draft = signal<Draft>(draftFrom(null));
  protected readonly dirty = signal(false);
  /** Set when the user presses "Cập nhật": empty required cells are only flagged after that. */
  protected readonly submitted = signal(false);
  protected readonly suggestion = signal<SpotSuggestion | null>(null);
  /** The cost price table has no USD/VND price for the selected date (spot must be typed). */
  protected readonly suggestionMissing = signal(false);

  protected readonly importing = signal(false);
  protected readonly importErrors = signal<ApiFieldError[]>([]);
  protected readonly importMessage = signal<string | null>(null);

  protected readonly confirmOpen = signal(false);
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);
  protected readonly staleError = signal(false);

  protected readonly errors = computed(() => draftErrors(this.draft()));
  protected readonly spotBuyMissing = computed(() => spotUnusable(this.draft().spotBuy));
  protected readonly spotSellMissing = computed(() => spotUnusable(this.draft().spotSell));
  /** Gaps typed but no spot yet: points cannot be shown. */
  protected readonly needsSpotHint = computed(
    () => (this.spotBuyMissing() || this.spotSellMissing()) && this.draft().rows.some((r) => r.gapBuy !== '' || r.gapSell !== ''),
  );
  protected readonly dateBeforeEffective = computed(() => {
    const e = this.effective();
    return !!e && this.draft().dataDate < e.version.dataDate;
  });
  /** Spot sell below spot buy (exact comparison). */
  protected readonly spotOrderInvalid = computed(() => {
    const d = this.draft();
    return SPOT_PATTERN.test(d.spotBuy) && SPOT_PATTERN.test(d.spotSell) && compareDecimal(d.spotSell, d.spotBuy) < 0;
  });
  protected readonly changeSummary = computed(() => {
    let changed = 0;
    let alerts = 0;
    for (const r of this.draft().rows) {
      const deltas = [this.delta(r, 'buy'), this.delta(r, 'sell')];
      if (deltas.some((d) => d === null || !/^-?0+(\.0+)?$/.test(d.change))) {
        changed++;
      }
      alerts += deltas.filter((d) => d?.alert).length;
    }
    return { changed, alerts };
  });
  protected readonly spotSuggestionDiffers = computed(() => {
    const s = this.suggestion();
    const d = this.draft();
    return !!s && (trimZeros(s.spotBuy) !== d.spotBuy || trimZeros(s.spotSell) !== d.spotSell);
  });

  constructor() {
    this.load();
  }

  // ---------------------------------------------------------------- loading

  protected load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api.current().subscribe({
      next: ({ current }) => {
        this.effective.set(current);
        this.resetDraft();
        this.loading.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.loadError.set(toApiError(err).detail);
        this.loading.set(false);
      },
    });
  }

  protected resetDraft(): void {
    this.draft.set(draftFrom(this.effective()));
    this.dirty.set(false);
    this.submitted.set(false);
    this.importErrors.set([]);
    this.importMessage.set(null);
    this.saveError.set(null);
    this.staleError.set(false);
    this.fetchSuggestion(this.draft().dataDate, !this.effective());
  }

  // ---------------------------------------------------------------- editing

  protected onCell(index: number, side: Side, kind: 'gap' | 'point', raw: string): void {
    this.draft.update((d) => editCell(d, index, side, kind, raw));
    this.dirty.set(true);
  }

  protected onSpot(side: Side, raw: string): void {
    const value = normalizeInput(raw);
    this.draft.update((d) => recompute(side === 'buy' ? { ...d, spotBuy: value } : { ...d, spotSell: value }));
    this.dirty.set(true);
  }

  protected onDate(value: string): void {
    this.draft.update((d) => ({ ...d, dataDate: value }));
    this.dirty.set(true);
    this.fetchSuggestion(value, true);
  }

  protected applySuggestion(): void {
    const s = this.suggestion();
    if (s) {
      this.draft.update((d) => recompute({ ...d, spotBuy: trimZeros(s.spotBuy), spotSell: trimZeros(s.spotSell) }));
      this.dirty.set(true);
    }
  }

  /** Looks up USD/VND cost price of the date; optionally applies it right away. */
  private fetchSuggestion(date: string, apply: boolean): void {
    this.suggestion.set(null);
    this.suggestionMissing.set(false);
    if (!this.canSuggestSpot() || !/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      return;
    }
    this.api.spotSuggestion(date).subscribe({
      next: (s) => {
        if (this.draft().dataDate !== s.dataDate) {
          return;
        }
        this.suggestion.set(s);
        if (apply) {
          this.applySuggestion();
        }
      },
      error: (err: HttpErrorResponse) => {
        this.suggestion.set(null);
        this.suggestionMissing.set(err.status === 404 && this.draft().dataDate === date);
      },
    });
  }

  protected delta(row: DraftRow, side: Side): GapDelta | null {
    return draftDelta(row, side, this.effective());
  }

  /** Red border: malformed value right away; empty entered cell only after an attempted "Cập nhật". */
  protected invalid(row: DraftRow, side: Side): boolean {
    const basis = side === 'buy' ? row.buyBasis : row.sellBasis;
    const value = basis === 'GAP' ? (side === 'buy' ? row.gapBuy : row.gapSell) : side === 'buy' ? row.pointBuy : row.pointSell;
    return value === '' ? this.submitted() && cellInvalid(row, side) : cellInvalid(row, side);
  }

  // ---------------------------------------------------------------- file import / template

  protected onFile(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.importing.set(true);
    this.importErrors.set([]);
    this.importMessage.set(null);
    this.api.importFile(file).subscribe({
      next: (imported) => {
        this.draft.set(draftFromImport(imported, this.draft()));
        this.dirty.set(true);
        this.importing.set(false);
        this.fetchSuggestion(this.draft().dataDate, false);
        this.toast.success(`Đã nạp "${file.name}" vào bảng nháp. Kiểm tra cột Δ rồi bấm Cập nhật.`);
      },
      error: (err: HttpErrorResponse) => {
        const e = toApiError(err);
        this.importMessage.set(e.detail);
        this.importErrors.set(e.errors ?? []);
        this.importing.set(false);
      },
    });
  }

  protected downloadTemplate(): void {
    this.api.template().subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'mau_duong_cong_gap.xlsx';
        a.click();
        URL.revokeObjectURL(url);
      },
      error: (err: HttpErrorResponse) => this.toast.error(toApiError(err).detail),
    });
  }

  // ---------------------------------------------------------------- publish

  protected openConfirm(): void {
    this.submitted.set(true);
    if (this.spotBuyMissing() || this.spotSellMissing()) {
      document.getElementById(this.spotBuyMissing() ? 'gc-spot-buy' : 'gc-spot-sell')?.focus();
    }
    if (this.errors().length > 0 || this.dateBeforeEffective() || this.spotOrderInvalid()) {
      return;
    }
    this.saveError.set(null);
    this.confirmOpen.set(true);
  }

  protected publish(): void {
    const d = this.draft();
    this.saving.set(true);
    this.saveError.set(null);
    this.api
      .create({
        dataDate: d.dataDate,
        spotBuy: d.spotBuy,
        spotSell: d.spotSell,
        rows: toRequestRows(d),
        basedOnVersionId: this.effective()?.version.id ?? null,
      })
      .subscribe({
        next: (saved) => {
          this.saving.set(false);
          this.confirmOpen.set(false);
          this.effective.set(saved);
          this.resetDraft();
          this.toast.success(`Đã cập nhật đường cong gap ngày ${formatIsoDateVi(saved.version.dataDate)}.`);
        },
        error: (err: HttpErrorResponse) => {
          const e = toApiError(err);
          this.saving.set(false);
          this.staleError.set(e.code === 'GAP_CURVE_STALE');
          this.saveError.set(e.errors?.length ? `${e.detail} ${e.errors.map((x) => x.message).join(' ')}` : e.detail);
        },
      });
  }
}

function trimZeros(v: string): string {
  return v.includes('.') ? v.replace(/0+$/, '').replace(/\.$/, '') : v;
}

