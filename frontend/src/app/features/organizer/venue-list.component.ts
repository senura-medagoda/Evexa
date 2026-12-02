import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { PageResponse, VenueSummary } from '../../core/models/api.models';
import { OrganizerService } from '../../core/services/organizer.service';
import { toApiError } from '../../core/util/api-error';

const PAGE_SIZE = 10;

@Component({
  selector: 'app-venue-list',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './venue-list.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class VenueListComponent {
  private readonly organizer = inject(OrganizerService);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(150)]],
    address: ['', [Validators.required, Validators.maxLength(255)]],
    city: ['', [Validators.required, Validators.maxLength(100)]],
  });

  protected readonly result = signal<PageResponse<VenueSummary> | null>(null);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly confirmDeleteId = signal<number | null>(null);

  protected readonly hasPrevious = computed(() => (this.result()?.page ?? 0) > 0);
  protected readonly hasNext = computed(() => {
    const result = this.result();
    return result !== null && result.page + 1 < result.totalPages;
  });

  constructor() {
    this.load(0);
  }

  protected goToPage(page: number): void {
    this.load(page);
  }

  protected create(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.errorMessage.set(null);
    this.organizer.createVenue(this.form.getRawValue()).subscribe({
      next: (venue) => {
        // A venue is useless until it has sections, so go straight to its page.
        void this.router.navigate(['/organizer/venues', venue.id]);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.saving.set(false);
      },
    });
  }

  protected askDelete(id: number): void {
    this.confirmDeleteId.set(id);
  }

  protected keep(): void {
    this.confirmDeleteId.set(null);
  }

  protected remove(id: number): void {
    this.errorMessage.set(null);
    this.organizer.deleteVenue(id).subscribe({
      next: () => {
        this.confirmDeleteId.set(null);
        this.load(this.result()?.page ?? 0);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.confirmDeleteId.set(null);
      },
    });
  }

  private load(page: number): void {
    this.loading.set(true);
    this.organizer.venues(page, PAGE_SIZE).subscribe({
      next: (result) => {
        this.result.set(result);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loading.set(false);
      },
    });
  }
}
