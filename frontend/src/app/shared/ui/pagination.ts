import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

/** Compact Bootstrap pagination with a "x–y / total" summary. Pages are zero-based. */
@Component({
  selector: 'app-pagination',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="d-flex flex-wrap align-items-center justify-content-between gap-2">
      <small class="text-muted">
        @if (total() > 0) {
          Hiển thị {{ from() }}–{{ to() }} / {{ total() }}
        } @else {
          Không có bản ghi
        }
      </small>
      @if (totalPages() > 1) {
        <nav aria-label="Phân trang">
          <ul class="pagination pagination-sm mb-0">
            <li class="page-item" [class.disabled]="page() === 0">
              <button type="button" class="page-link" (click)="pageChange.emit(page() - 1)" aria-label="Trang trước">
                <i class="ti ti-chevron-left" aria-hidden="true"></i>
              </button>
            </li>
            @for (p of pages(); track p) {
              <li class="page-item" [class.active]="p === page()">
                <button type="button" class="page-link" (click)="pageChange.emit(p)"
                  [attr.aria-current]="p === page() ? 'page' : null">{{ p + 1 }}</button>
              </li>
            }
            <li class="page-item" [class.disabled]="page() >= totalPages() - 1">
              <button type="button" class="page-link" (click)="pageChange.emit(page() + 1)" aria-label="Trang sau">
                <i class="ti ti-chevron-right" aria-hidden="true"></i>
              </button>
            </li>
          </ul>
        </nav>
      }
    </div>
  `,
})
export class Pagination {
  readonly page = input.required<number>();
  readonly size = input.required<number>();
  readonly total = input.required<number>();
  readonly pageChange = output<number>();

  protected readonly totalPages = computed(() => Math.max(1, Math.ceil(this.total() / this.size())));
  protected readonly from = computed(() => this.page() * this.size() + 1);
  protected readonly to = computed(() => Math.min(this.total(), (this.page() + 1) * this.size()));
  /** Up to 5 page numbers around the current page. */
  protected readonly pages = computed(() => {
    const last = this.totalPages() - 1;
    const start = Math.max(0, Math.min(this.page() - 2, last - 4));
    const end = Math.min(last, start + 4);
    return Array.from({ length: end - start + 1 }, (_, i) => start + i);
  });
}
