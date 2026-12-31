export type Role = "USER" | "ADMIN";

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
}

export interface CurrentUser {
  id: number;
  username: string;
  displayName: string;
  role: Role;
}

export interface JwtPayload {
  sub: string;
  iss: string;
  iat: number;
  exp: number;
  nbf?: number;
}