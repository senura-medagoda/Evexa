import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, catchError, map, of, switchMap } from 'rxjs';
import { Section, TicketCategory } from '../../core/models/api.models';
import { OrganizerService } from '../../core/services/organizer.service';
import { toApiError } from '../../core/util/api-error';

/** Lists, adds, edits and deletes the ticket categories (price per section) of one event. */
@Component({
  selector: 'app-category-manager',
  imports: [ReactiveFormsModule, CurrencyPipe],
  templateUrl: './category-manager.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CategoryManagerComponent {
  readonly eventId = input.required<number>();
  readonly venueId = input.required<number>();
  readonly categories = input.required<TicketCategory[]>();
  readonly changed = output<void>();

  private readonly organizer = inject(OrganizerService);
  private readonly fb = inject(NonNullableFormBuilder);

  /** The sections of the event's venue, reloaded whenever the venue changes. */
  protected readonly sections = toSignal(
    toObservable(this.venueId).pipe(
      switchMap((id) =>
        this.organizer.venue(id).pipe(
          map((venue) => venue.sections),
          catchError(() => of([] as Section[])),
        ),
      ),
    ),
    { initialValue: [] as Section[] },
  );

  protected readonly addForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    sectionId: [0, [Validators.min(1)]],
    price: [0, [Validators.required, Validators.min(0)]],
  });
  protected readonly editForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    price: [0, [Validators.required, Validators.min(0)]],
  });

  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly editingId = signal<number | null>(null);
  protected readonly confirmDeleteId = signal<number | null>(null);

  protected add(): void {
    if (this.addForm.invalid) {
      this.addForm.markAllAsTouched();
      return;
    }
    this.run(this.organizer.addCategory(this.eventId(), this.addForm.getRawValue()), () =>
      this.addForm.reset({ name: '', sectionId: 0, price: 0 }),
    );
  }

  protected startEdit(category: TicketCategory): void {
    this.editForm.setValue({ name: category.name, price: category.price });
    this.editingId.set(category.id);
  }

  protected cancelEdit(): void {
    this.editingId.set(null);
  }

  protected saveEdit(categoryId: number): void {
    if (this.editForm.invalid) {
      this.editForm.markAllAsTouched();
      return;
    }
    this.run(
      this.organizer.updateCategory(this.eventId(), categoryId, this.editForm.getRawValue()),
      () => this.editingId.set(null),
    );
  }

  protected askDelete(id: number): void {
    this.confirmDeleteId.set(id);
  }

  protected keep(): void {
    this.confirmDeleteId.set(null);
  }

  protected remove(categoryId: number): void {
    this.run(this.organizer.deleteCategory(this.eventId(), categoryId), () => this.confirmDeleteId.set(null));
  }

  private run(call: Observable<unknown>, onDone: () => void): void {
    this.saving.set(true);
    this.errorMessage.set(null);
    call.subscribe({
      next: () => {
        onDone();
        this.saving.set(false);
        this.changed.emit();
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.confirmDeleteId.set(null);
        this.saving.set(false);
      },
    });
  }
}
