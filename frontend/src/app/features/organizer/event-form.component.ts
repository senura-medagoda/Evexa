import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import {
  EVENT_CATEGORIES,
  EventCategory,
  EventDetail,
  EventRequest,
  VenueSummary,
} from '../../core/models/api.models';
import { OrganizerService } from '../../core/services/organizer.service';
import { toApiError } from '../../core/util/api-error';
import { fromLocalInput, toLocalInput } from '../../core/util/datetime';
import { StatusBadgeComponent } from '../../shared/status-badge.component';
import { CategoryManagerComponent } from './category-manager.component';

function endAfterStart(group: AbstractControl): ValidationErrors | null {
  const start = group.get('startTime')?.value as string;
  const end = group.get('endTime')?.value as string;
  return start && end && new Date(end) <= new Date(start) ? { endBeforeStart: true } : null;
}

@Component({
  selector: 'app-event-form',
  imports: [ReactiveFormsModule, RouterLink, DatePipe, StatusBadgeComponent, CategoryManagerComponent],
  templateUrl: './event-form.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EventFormComponent {
  private readonly organizer = inject(OrganizerService);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly route = inject(ActivatedRoute);

  /** null when creating a new event. */
  protected readonly eventId: number | null =
    this.route.snapshot.paramMap.get('id') === null ? null : Number(this.route.snapshot.paramMap.get('id'));

  protected readonly categories = EVENT_CATEGORIES;
  protected readonly venues = signal<VenueSummary[]>([]);
  protected readonly event = signal<EventDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly notice = signal<string | null>(
    this.route.snapshot.queryParamMap.has('created')
      ? 'Event created as a draft. Now add its ticket categories, then publish it.'
      : null,
  );
  protected readonly confirmCancel = signal(false);

  protected readonly form = this.fb.group(
    {
      title: ['', [Validators.required, Validators.maxLength(200)]],
      description: ['', [Validators.maxLength(2000)]],
      category: ['CONCERT' as EventCategory, [Validators.required]],
      venueId: [0, [Validators.min(1)]],
      startTime: ['', [Validators.required]],
      endTime: ['', [Validators.required]],
      posterUrl: ['', [Validators.maxLength(500), Validators.pattern(/^https?:\/\/\S+$/)]],
    },
    { validators: endAfterStart },
  );

  constructor() {
    this.organizer.venues(0, 100).subscribe({
      next: (page) => this.venues.set(page.content),
      error: (error: unknown) => this.errorMessage.set(toApiError(error).message),
    });
    if (this.eventId === null) {
      this.loading.set(false);
    } else if (!Number.isInteger(this.eventId) || this.eventId <= 0) {
      this.errorMessage.set('That event link is not valid.');
      this.loading.set(false);
    } else {
      this.reload();
    }
  }

  protected save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    const request: EventRequest = {
      title: raw.title.trim(),
      description: raw.description.trim() === '' ? null : raw.description.trim(),
      category: raw.category,
      venueId: raw.venueId,
      startTime: fromLocalInput(raw.startTime),
      endTime: fromLocalInput(raw.endTime),
      posterUrl: raw.posterUrl.trim() === '' ? null : raw.posterUrl.trim(),
    };

    this.saving.set(true);
    this.errorMessage.set(null);
    this.notice.set(null);

    if (this.eventId === null) {
      this.organizer.createEvent(request).subscribe({
        next: (created) => {
          void this.router.navigate(['/organizer/events', created.id, 'edit'], { queryParams: { created: 1 } });
        },
        error: (error: unknown) => this.fail(error),
      });
    } else {
      this.organizer.updateEvent(this.eventId, request).subscribe({
        next: (updated) => {
          this.applyEvent(updated);
          this.notice.set('Changes saved.');
          this.saving.set(false);
        },
        error: (error: unknown) => this.fail(error),
      });
    }
  }

  protected publish(): void {
    this.change(this.organizer.publish(this.eventId ?? 0), 'Event published. Customers can see it now.');
  }

  protected unpublish(): void {
    this.change(this.organizer.unpublish(this.eventId ?? 0), 'Event moved back to draft.');
  }

  protected askCancel(): void {
    this.confirmCancel.set(true);
  }

  protected keep(): void {
    this.confirmCancel.set(false);
  }

  protected cancelEvent(): void {
    this.change(this.organizer.cancelEvent(this.eventId ?? 0), 'Event cancelled.');
  }

  protected reload(): void {
    if (this.eventId === null) {
      return;
    }
    this.organizer.event(this.eventId).subscribe({
      next: (event) => {
        this.applyEvent(event);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }

  private change(call: Observable<EventDetail>, success: string): void {
    this.saving.set(true);
    this.errorMessage.set(null);
    this.notice.set(null);
    call.subscribe({
      next: (event) => {
        this.applyEvent(event);
        this.notice.set(success);
        this.confirmCancel.set(false);
        this.saving.set(false);
      },
      error: (error: unknown) => {
        this.fail(error);
        this.confirmCancel.set(false);
      },
    });
  }

  private applyEvent(event: EventDetail): void {
    this.event.set(event);
    this.form.setValue({
      title: event.title,
      description: event.description ?? '',
      category: event.category,
      venueId: event.venue.id,
      startTime: toLocalInput(event.startTime),
      endTime: toLocalInput(event.endTime),
      posterUrl: event.posterUrl ?? '',
    });
  }

  private fail(error: unknown): void {
    this.errorMessage.set(toApiError(error).message);
    this.saving.set(false);
  }
}
