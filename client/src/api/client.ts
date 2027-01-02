import { useAuthStore } from "../features/auth/store/authStore";
import { ApiError } from "./errors";
import type { ApiErrorResponse } from "./types";

const BASE_URL = import.meta.env.VITE_API_BASE_URL;

interface ApiFetchOptions extends RequestInit {
  auth?: boolean;
}

export async function apiFetch<T>(
  endpoint: string,
  options: ApiFetchOptions = {}
): Promise<T> {

  const { auth = true, ...requestOptions } = options;

  const token = auth
    ? useAuthStore.getState().token
    : null;

  const headers = new Headers(requestOptions.headers);

  headers.set("Accept", "application/json");

  if (
    typeof requestOptions.body === "string" &&
    !headers.has("Content-Type")
  ) {
    headers.set("Content-Type", "application/json");
  }

  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  const response = await fetch(`${BASE_URL}${endpoint}`, {
    ...requestOptions,
    headers,
  });

  if (!response.ok) {

    if (
      response.status === 401 &&
      token &&
      useAuthStore.getState().token === token
    ) {
      useAuthStore.getState().clearToken();
    }

    const errorBody: ApiErrorResponse | null =
      await response.json().catch(() => null);

    throw new ApiError(
      errorBody?.message ||
        errorBody?.detail ||
        `Request failed with status ${response.status}`,
      response.status,
      errorBody?.errors ?? []
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  if (response.status === 202) {
    const body = await response.text();
    return (body.trim() ? JSON.parse(body) : undefined) as T;
  }

  return (await response.json()) as T;
}
