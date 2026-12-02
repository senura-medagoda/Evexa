import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { CheckInResponse, EventSummary } from '../../core/models/api.models';
import { CheckInService } from '../../core/services/check-in.service';
import { EventService } from '../../core/services/event.service';
import { toApiError } from '../../core/util/api-error';
import { decodeQr } from './qr-scan.util';

export interface ScanResult {
  ok: boolean;
  code: string;
  at: Date;
  message: string;
  ticket: CheckInResponse | null;
}

const SCAN_INTERVAL_MS = 250;
const SAME_CODE_PAUSE_MS = 4000; // do not re-submit the same QR code while it is still in front of the camera
const MAX_FRAME_WIDTH = 640;
const HISTORY_SIZE = 8;

@Component({
  selector: 'app-scanner',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './scanner.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ScannerComponent {
  private readonly events = inject(EventService);
  private readonly checkIns = inject(CheckInService);
  private readonly fb = inject(NonNullableFormBuilder);

  private readonly video = viewChild.required<ElementRef<HTMLVideoElement>>('video');
  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private stream: MediaStream | null = null;
  private timer: ReturnType<typeof setInterval> | null = null;
  private lastCode = '';
  private lastCodeAt = 0;

  protected readonly eventList = signal<EventSummary[]>([]);
  protected readonly eventId = signal<number | null>(null);
  protected readonly loadingEvents = signal(true);
  protected readonly cameraOn = signal(false);
  protected readonly cameraError = signal<string | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly latest = signal<ScanResult | null>(null);
  protected readonly history = signal<ScanResult[]>([]);

  protected readonly manual = this.fb.group({ code: ['', [Validators.required, Validators.maxLength(64)]] });

  constructor() {
    inject(DestroyRef).onDestroy(() => this.stopCamera());

    this.events.search({ q: '', category: '', city: '', page: 0, size: 50 }).subscribe({
      next: (page) => {
        this.eventList.set(page.content);
        this.loadingEvents.set(false);
      },
      error: (error: unknown) => {
        this.errorMessage.set(toApiError(error).message);
        this.loadingEvents.set(false);
      },
    });
  }

  protected onEventChange(event: Event): void {
    const value = Number((event.target as HTMLSelectElement).value);
    this.eventId.set(Number.isInteger(value) && value > 0 ? value : null);
  }

  protected submitManual(): void {
    if (this.manual.invalid) {
      this.manual.markAllAsTouched();
      return;
    }
    this.submit(this.manual.getRawValue().code.trim());
    this.manual.reset();
  }

  protected async startCamera(): Promise<void> {
    this.cameraError.set(null);
    if (!navigator.mediaDevices?.getUserMedia) {
      this.cameraError.set('This browser cannot use the camera here. Use HTTPS (or localhost) and a modern browser.');
      return;
    }
    try {
      this.stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: { ideal: 'environment' } },
        audio: false,
      });
      const video = this.video().nativeElement;
      video.srcObject = this.stream;
      await video.play();
      this.cameraOn.set(true);
      this.timer = setInterval(() => this.scanFrame(), SCAN_INTERVAL_MS);
    } catch {
      this.stopCamera();
      this.cameraError.set('Could not start the camera. Allow camera access in the browser and try again.');
    }
  }

  protected stopCamera(): void {
    if (this.timer !== null) {
      clearInterval(this.timer);
      this.timer = null;
    }
    this.stream?.getTracks().forEach((track) => track.stop());
    this.stream = null;
    this.cameraOn.set(false);
  }

  private scanFrame(): void {
    const video = this.video().nativeElement;
    if (this.busy() || this.eventId() === null || video.readyState < 2 || video.videoWidth === 0) {
      return;
    }
    const scale = Math.min(1, MAX_FRAME_WIDTH / video.videoWidth);
    const width = Math.round(video.videoWidth * scale);
    const height = Math.round(video.videoHeight * scale);
    const canvas = this.canvas().nativeElement;
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext('2d', { willReadFrequently: true });
    if (context === null) {
      return;
    }
    context.drawImage(video, 0, 0, width, height);
    const code = decodeQr(context.getImageData(0, 0, width, height).data, width, height);
    if (code === null) {
      return;
    }
    const now = Date.now();
    if (code === this.lastCode && now - this.lastCodeAt < SAME_CODE_PAUSE_MS) {
      return;
    }
    this.lastCode = code;
    this.lastCodeAt = now;
    this.submit(code);
  }

  private submit(code: string): void {
    const eventId = this.eventId();
    if (eventId === null) {
      this.errorMessage.set('Choose the event you are checking in for first.');
      return;
    }
    this.errorMessage.set(null);
    this.busy.set(true);
    this.checkIns.checkIn({ eventId, code }).subscribe({
      next: (ticket) =>
        this.record({ ok: true, code, at: new Date(), message: 'Checked in', ticket }),
      error: (error: unknown) =>
        this.record({ ok: false, code, at: new Date(), message: toApiError(error).message, ticket: null }),
    });
  }

  private record(result: ScanResult): void {
    this.latest.set(result);
    this.history.update((items) => [result, ...items].slice(0, HISTORY_SIZE));
    this.busy.set(false);
  }
}
