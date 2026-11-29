import { HttpErrorResponse } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { toApiError } from './api-error';

describe('toApiError', () => {
  it('explains a network failure', () => {
    const result = toApiError(new HttpErrorResponse({ status: 0 }));
    expect(result.message).toContain('Cannot reach the server');
  });

  it('uses the detail and field errors of a ProblemDetail body', () => {
    const result = toApiError(
      new HttpErrorResponse({
        status: 400,
        error: { title: 'Bad Request', detail: 'Validation failed', errors: { email: 'must be valid' } },
      }),
    );
    expect(result.message).toBe('Validation failed');
    expect(result.fieldErrors['email']).toBe('must be valid');
  });

  it('falls back to a generic message for unknown errors', () => {
    expect(toApiError('boom').message).toBe('Something went wrong. Please try again.');
  });
});
