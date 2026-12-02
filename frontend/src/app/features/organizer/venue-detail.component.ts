import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { VenueDetail } from '../../core/models/api.models';
import { OrganizerService } from '../../core/services/organizer.service';
import { toApiError } from '../../core/util/api-error';

@Component({
  selector: 'app-venue-detail',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './venue-detail.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class VenueDetailComponent {
  private readonly organizer = inject(OrganizerService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly venueId = Number(inject(ActivatedRoute).snapshot.paramMap.get('id'));

  protected readonly venue = signal<VenueDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly notice = signal<string | null>(null);

  protected readonly venueForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(150)]],
    address: ['', [Validators.required, Validators.maxLength(255)]],
    city: ['', [Validators.required, Validators.maxLength(100)]],
  });

  protected readonly sectionForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    rows: [5, [Validators.required, Validators.min(1), Validators.max(26)]],
    seatsPerRow: [10, [Validators.required, Validators.min(1), Validators.max(50)]],
  });

  constructor() {
    if (!Number.isInteger(this.venueId) || this.venueId <= 0) {
      this.errorMessage.set('That venue link is not valid.');
      this.loading.set(false);
      return;
    }
    this.load();
  }

  protected saveVenue(): void {
    if (this.venueForm.invalid) {
      this.venueForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.errorMessage.set(null);
    this.organizer.updateVenue(this.venueId, this.venueForm.getRawValue()).subscribe({
      next: () => {
        this.notice.set('Venue details saved.');
        this.saving.set(false);
        this.load();
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.saving.set(false);
      },
    });
  }

  protected addSection(): void {
    if (this.sectionForm.invalid) {
      this.sectionForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.errorMessage.set(null);
    this.organizer.addSection(this.venueId, this.sectionForm.getRawValue()).subscribe({
      next: () => {
        this.notice.set('Section added.');
        this.sectionForm.reset({ name: '', rows: 5, seatsPerRow: 10 });
        this.saving.set(false);
        this.load();
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.saving.set(false);
      },
    });
  }

  private load(): void {
    this.organizer.venue(this.venueId).subscribe({
      next: (venue) => {
        this.venue.set(venue);
        this.venueForm.setValue({ name: venue.name, address: venue.address, city: venue.city });
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }
}
