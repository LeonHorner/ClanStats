import { HttpErrorResponse } from '@angular/common/http';

/** Whether a failed request was answered with 404 Not Found. */
export function isNotFound(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 404;
}
