import type { ApiFieldError } from "./types";

export class ApiError extends Error {
  readonly status: number;
  readonly errors: ApiFieldError[];

  constructor(
    message: string,
    status: number,
    errors: ApiFieldError[] = []
  ) {
    super(message);

    this.name = "ApiError";
    this.status = status;
    this.errors = errors;
  }
}