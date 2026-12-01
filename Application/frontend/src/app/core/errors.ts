import { HttpErrorResponse } from '@angular/common/http';

/** Shape of the backend error envelope: `{ "error": { code, message, details } }`. */
export interface ApiErrorBody {
  code?: string;
  message?: string;
  details?: Record<string, string>;
}

/** Free hosting stops the API when idle; the first request after that gets a gateway error. */
export const SERVER_WAKING_MESSAGE =
  'The server is starting up after being idle (this can take up to a minute). Please try again shortly.';

export function apiError(error: unknown): ApiErrorBody & { status?: number } {
  if (error instanceof HttpErrorResponse) {
    const body = (error.error as { error?: ApiErrorBody } | null)?.error ?? {};
    return { ...body, status: error.status };
  }
  return {};
}

export function apiErrorMessage(error: unknown, fallback: string): string {
  const { status, message } = apiError(error);
  if (status === 0) return 'Cannot reach the server. Check your connection and try again.';
  if (status === 403) return 'You do not have permission to do that.';
  if (status === 502 || status === 503 || status === 504) return SERVER_WAKING_MESSAGE;
  return message ?? fallback;
}
