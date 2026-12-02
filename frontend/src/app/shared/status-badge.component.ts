import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

const BASE = 'rounded-full px-2 py-0.5 text-xs font-medium ';

@Component({
  selector: 'app-status-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span [class]="classes()">{{ status() }}</span>`,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();

  protected readonly classes = computed(() => {
    switch (this.status()) {
      case 'CONFIRMED':
      case 'ACTIVE':
        return BASE + 'bg-emerald-100 text-emerald-800';
      case 'PENDING':
        return BASE + 'bg-amber-100 text-amber-800';
      case 'CANCELLED':
      case 'EXPIRED':
        return BASE + 'bg-red-100 text-red-800';
      default:
        return BASE + 'bg-slate-100 text-slate-700';
    }
  });
}
