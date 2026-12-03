import { TitleCasePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-status-badge',
  imports: [TitleCasePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="status-badge" [attr.data-tone]="tone()">{{ label() | titlecase }}</span>`,
})
export class StatusBadgeComponent {
  readonly status = input.required<string>();

  protected readonly label = computed(() => this.status().replaceAll('_', ' '));

  protected readonly tone = computed(() => {
    switch (this.status()) {
      case 'CONFIRMED':
      case 'ACTIVE':
        return 'success';
      case 'PUBLISHED':
        return 'accent';
      case 'PENDING':
      case 'PENDING_APPROVAL':
        return 'warning';
      case 'CANCELLED':
      case 'EXPIRED':
      case 'BLOCKED':
      case 'DELETED':
        return 'danger';
      default:
        return 'neutral';
    }
  });
}
