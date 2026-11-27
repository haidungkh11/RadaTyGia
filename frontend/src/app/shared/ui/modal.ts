import {
  ChangeDetectionStrategy,
  Component,
  effect,
  ElementRef,
  input,
  output,
  viewChild,
} from '@angular/core';

/**
 * Accessible modal built on the native <dialog> element (focus trap, Esc, backdrop) with Bootstrap/Berry styling.
 * Content goes in the default slot; buttons in the `[modal-footer]` slot.
 */
@Component({
  selector: 'app-modal',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog #dialog class="app-modal" [attr.aria-labelledby]="titleId" (cancel)="onCancel($event)">
      <div class="modal-content" [class.modal-lg-content]="size() === 'lg'">
        <div class="modal-header">
          <h5 class="modal-title" [id]="titleId">{{ title() }}</h5>
          <button type="button" class="btn-close" aria-label="Đóng" (click)="closed.emit()"></button>
        </div>
        <div class="modal-body">
          <ng-content />
        </div>
        <div class="modal-footer">
          <ng-content select="[modal-footer]" />
        </div>
      </div>
    </dialog>
  `,
})
export class Modal {
  readonly open = input.required<boolean>();
  readonly title = input.required<string>();
  readonly size = input<'md' | 'lg'>('md');
  readonly closed = output<void>();

  private static seq = 0;
  protected readonly titleId = `modal-title-${++Modal.seq}`;
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    effect(() => {
      const el = this.dialog().nativeElement;
      if (this.open() && !el.open) {
        // showModal is missing in some test DOMs; fall back to the open attribute.
        if (typeof el.showModal === 'function') {
          el.showModal();
        } else {
          el.setAttribute('open', '');
        }
      } else if (!this.open() && el.open) {
        if (typeof el.close === 'function') {
          el.close();
        } else {
          el.removeAttribute('open');
        }
      }
    });
  }

  protected onCancel(event: Event): void {
    event.preventDefault();
    this.closed.emit();
  }
}
