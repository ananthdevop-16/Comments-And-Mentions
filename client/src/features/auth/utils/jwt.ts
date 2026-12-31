import { jwtDecode } from "jwt-decode";
import type { JwtPayload } from "../types";

export function decodeToken(
  token: string
): JwtPayload | null {

  try {
    return jwtDecode<JwtPayload>(token);
  } catch {
    return null;
  }
}

export function isTokenExpired(
  token: string
): boolean {

  const payload = decodeToken(token);

  if (!payload || !Number.isFinite(payload.exp)) {
    return true;
  }

  const currentTime = Math.floor(Date.now() / 1000);

  return payload.exp <= currentTime;
}

export function getUserId(
  token: string
): string | null {

  const payload = decodeToken(token);

  return payload?.sub ?? null;
}