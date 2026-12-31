import { apiFetch } from "../../../api/client";

import type {
  LoginRequest,
  LoginResponse,
  CurrentUser,
} from "../types";

export function login(
  credentials: LoginRequest
): Promise<LoginResponse> {

  return apiFetch<LoginResponse>("/auth/login", {
    method: "POST",
    auth: false,
    body: JSON.stringify(credentials),
  });
}

export function getCurrentUser(): Promise<CurrentUser> {

  return apiFetch<CurrentUser>("/users/me");
}