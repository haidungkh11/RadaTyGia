import { ChangeDetectionStrategy, Component, inject, Injectable, signal } from '@angular/core';

export interface Toast {
  id: number;
  kind: 'success' | 'danger' | 'info';
  message: string;
}

/** Lightweight notification queue (auto-dismiss after 4 s). */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private seq = 0;
  readonly toasts = signal<Toast[]>([]);

  success(message: string): void {
    this.push('success', message);
  }

  error(message: string): void {
    this.push('danger', message);
  }

  dismiss(id: number): void {
    this.toasts.update((list) => list.filter((t) => t.id !== id));
  }

  private push(kind: Toast['kind'], message: string): void {
    const id = ++this.seq;
    this.toasts.update((list) => [...list, { id, kind, message }]);
    setTimeout(() => this.dismiss(id), 4000);
  }
}

@Component({
  selector: 'app-toast-container',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="toast-stack" aria-live="polite">
      @for (t of toasts.toasts(); track t.id) {
        <div class="toast show align-items-center border-0 text-white" [class]="'bg-' + t.kind" role="status">
          <div class="d-flex">
            <div class="toast-body d-flex align-items-center gap-2">
              <i [class]="t.kind === 'success' ? 'ti ti-circle-check' : 'ti ti-alert-circle'" aria-hidden="true"></i>
              {{ t.message }}
            </div>
            <button type="button" class="btn-close btn-close-white me-2 m-auto" aria-label="Đóng"
              (click)="toasts.dismiss(t.id)"></button>
          </div>
        </div>
      }
    </div>
  `,
})
export class ToastContainer {
  protected readonly toasts = inject(ToastService);
}
