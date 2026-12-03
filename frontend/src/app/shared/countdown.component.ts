import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { parseInstant } from '../core/util/instant';

/** Counts down to a server timestamp and tells its parent once when the time is up. */
@Component({
  selector: 'app-countdown',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="font-semibold tabular-nums" [class.text-danger]="urgent()">{{
    label()
  }}</span>`,
})
export class CountdownComponent {
  readonly expiresAt = input.required<string>();
  readonly expired = output<void>();

  private readonly now = signal(Date.now());
  private readonly remainingMs = computed(() =>
    Math.max(0, parseInstant(this.expiresAt()) - this.now()),
  );
  private notified = false;

  protected readonly urgent = computed(() => this.remainingMs() < 60_000);
  protected readonly label = computed(() => {
    const totalSeconds = Math.ceil(this.remainingMs() / 1000);
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = totalSeconds % 60;
    return `${minutes}:${seconds.toString().padStart(2, '0')}`;
  });

  constructor() {
    const timer = setInterval(() => this.now.set(Date.now()), 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));

    effect(() => {
      if (this.remainingMs() === 0 && !this.notified) {
        this.notified = true;
        this.expired.emit();
      }
    });
  }
}
