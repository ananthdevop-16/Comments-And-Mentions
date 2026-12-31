export interface ApiFieldError {
  field: string;
  message: string;
}

export interface ApiErrorResponse {
  status?: number;
  error?: string;
  message?: string;
  detail?: string;
  path?: string;
  timestamp?: string;
  errors?: ApiFieldError[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}