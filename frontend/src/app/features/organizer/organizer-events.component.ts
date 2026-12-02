import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { EventStatus, EventSummary, PageResponse } from '../../core/models/api.models';
import { OrganizerService } from '../../core/services/organizer.service';
import { toApiError } from '../../core/util/api-error';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

const PAGE_SIZE = 10;

@Component({
  selector: 'app-organizer-events',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, StatusBadgeComponent],
  templateUrl: './organizer-events.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class OrganizerEventsComponent {
  private readonly organizer = inject(OrganizerService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly statuses: readonly EventStatus[] = ['DRAFT', 'PUBLISHED', 'CANCELLED'];
  protected readonly filter = this.fb.group({ status: [''] });

  protected readonly result = signal<PageResponse<EventSummary> | null>(null);
  protected readonly loading = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);
  protected readonly busyId = signal<number | null>(null);
  protected readonly confirmCancelId = signal<number | null>(null);
  private readonly currentPage = signal(0);

  protected readonly hasPrevious = computed(() => (this.result()?.page ?? 0) > 0);
  protected readonly hasNext = computed(() => {
    const result = this.result();
    return result !== null && result.page + 1 < result.totalPages;
  });

  constructor() {
    this.load(0);
  }

  protected apply(): void {
    this.load(0);
  }

  protected goToPage(page: number): void {
    this.load(page);
  }

  protected publish(id: number): void {
    this.act(id, this.organizer.publish(id), 'Event published. Customers can see it now.');
  }

  protected unpublish(id: number): void {
    this.act(id, this.organizer.unpublish(id), 'Event moved back to draft.');
  }

  protected askCancel(id: number): void {
    this.confirmCancelId.set(id);
  }

  protected keep(): void {
    this.confirmCancelId.set(null);
  }

  protected cancel(id: number): void {
    this.act(id, this.organizer.cancelEvent(id), 'Event cancelled.');
  }

  private act(id: number, call: Observable<unknown>, success: string): void {
    this.busyId.set(id);
    this.errorMessage.set(null);
    this.notice.set(null);
    call.subscribe({
      next: () => {
        this.notice.set(success);
        this.busyId.set(null);
        this.confirmCancelId.set(null);
        this.load(this.currentPage());
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.busyId.set(null);
        this.confirmCancelId.set(null);
      },
    });
  }

  private load(page: number): void {
    this.loading.set(true);
    const status = this.filter.getRawValue().status as EventStatus | '';
    this.organizer.events(status, page, PAGE_SIZE).subscribe({
      next: (result) => {
        this.result.set(result);
        this.currentPage.set(result.page);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }
}
