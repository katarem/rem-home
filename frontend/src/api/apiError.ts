/** An API call answered with a non-2xx status; `status` drives what the UI tells the user. */
export class ApiError extends Error {
  readonly status: number;

  constructor(status: number) {
    super(`API request failed with HTTP ${String(status)}`);
    this.name = 'ApiError';
    this.status = status;
  }
}

export function isApiError(error: unknown, status?: number): error is ApiError {
  return error instanceof ApiError && (status === undefined || error.status === status);
}
