import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { AuthService } from '../../../core/auth/auth.service';
import { toApiError } from '../../../core/http/api-error';
import { Modal } from '../../../shared/ui/modal';
import { ToastService } from '../../../shared/ui/toast';
import { ExcelImportDialog } from '../../data-import/excel-import.dialog';
import { AdminApiService, Branch, BranchStatus, REGION_LABELS, Region } from '../admin-api.service';

type ListState = { status: 'loading' } | { status: 'ok'; items: Branch[] } | { status: 'error'; message: string };

const CODE_PATTERN = /^[A-Za-z0-9_-]{2,20}$/;

/**
 * Danh mục chi nhánh (spec 3.1). Branches are deactivated instead of deleted, so users and customers keep their
 * history. Branch codes are normalised to upper case by the backend.
 */
@Component({
  selector: 'app-branches-page',
  imports: [DatePipe, ReactiveFormsModule, Modal, ExcelImportDialog],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './branches.page.html',
})
export class BranchesPage {
  private readonly api = inject(AdminApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly regions = Object.keys(REGION_LABELS) as Region[];
  protected readonly regionLabels = REGION_LABELS;
  protected readonly canManage = computed(() => this.auth.can('BRANCH_MANAGE'));

  protected readonly state = signal<ListState>({ status: 'loading' });
  protected readonly items = computed(() => {
    const s = this.state();
    return s.status === 'ok' ? s.items : [];
  });
  protected readonly errorMessage = computed(() => {
    const s = this.state();
    return s.status === 'error' ? s.message : '';
  });

  protected readonly editing = signal<Branch | null>(null);
  protected readonly dialogOpen = signal(false);
  protected readonly importOpen = signal(false);
  protected readonly saving = signal(false);
  protected readonly dialogError = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    code: ['', [Validators.required, Validators.pattern(CODE_PATTERN)]],
    name: ['', [Validators.required, Validators.maxLength(150)]],
    region: [null as Region | null],
    status: ['ACTIVE' as BranchStatus, [Validators.required]],
  });

  constructor() {
    this.load();
  }

  protected load(): void {
    this.state.set({ status: 'loading' });
    this.api.branches().subscribe({
      next: (items) => this.state.set({ status: 'ok', items }),
      error: (err: HttpErrorResponse) => this.state.set({ status: 'error', message: toApiError(err).detail }),
    });
  }

  protected openCreate(): void {
    this.editing.set(null);
    this.form.reset({ code: '', name: '', region: null, status: 'ACTIVE' });
    this.dialogError.set(null);
    this.dialogOpen.set(true);
  }

  protected openEdit(branch: Branch): void {
    this.editing.set(branch);
    this.form.reset({ code: branch.code, name: branch.name, region: branch.region, status: branch.status });
    this.dialogError.set(null);
    this.dialogOpen.set(true);
  }

  protected close(): void {
    this.dialogOpen.set(false);
    this.saving.set(false);
  }

  protected invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.touched && c.invalid;
  }

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.dialogError.set(null);
    const v = this.form.getRawValue();
    const current = this.editing();
    const body = { code: v.code.trim(), name: v.name.trim(), region: v.region, status: v.status };
    const request$ = current
      ? this.api.updateBranch(current.id, { ...body, version: current.version })
      : this.api.createBranch(body);
    request$.subscribe({
      next: (saved) => {
        this.close();
        this.toast.success(current ? `Đã cập nhật chi nhánh ${saved.code}.` : `Đã thêm chi nhánh ${saved.code}.`);
        this.load();
      },
      error: (err: HttpErrorResponse) => {
        this.dialogError.set(toApiError(err).detail);
        this.saving.set(false);
      },
    });
  }
}
