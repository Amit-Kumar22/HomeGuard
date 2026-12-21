import { isAxiosError } from 'axios';

export interface FieldError {
  field: string;
  message: string;
}

/** An error whose message can be shown to the user. */
export class ApiFailure extends Error {
  constructor(
    message: string,
    /** Null when the server could not be reached. */
    readonly status: number | null,
    readonly code: string | null = null,
    readonly fieldErrors: FieldError[] = [],
  ) {
    super(message);
    this.name = 'ApiFailure';
  }

  /** Trying again later may work, so queued work must be kept. */
  get isTemporary(): boolean {
    return this.status === null || this.status === 401 || this.status === 429 || this.status >= 500;
  }
}

export function toApiFailure(error: unknown): ApiFailure {
  if (error instanceof ApiFailure) return error;
  if (isAxiosError(error)) {
    if (!error.response) {
      return new ApiFailure('Could not reach HomeGuard. Check your internet connection.', null);
    }
    const body = error.response.data as
      | { message?: string; code?: string; fieldErrors?: FieldError[] }
      | undefined;
    return new ApiFailure(
      body?.message ?? 'Something went wrong. Please try again.',
      error.response.status,
      body?.code ?? null,
      body?.fieldErrors ?? [],
    );
  }
  return new ApiFailure('Something went wrong. Please try again.', 500);
}
