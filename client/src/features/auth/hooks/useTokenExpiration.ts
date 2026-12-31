import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";

import { useAuthStore } from "../store/authStore";
import { decodeToken } from "../utils/jwt";

export function useTokenExpiration() {

  const token = useAuthStore((state) => state.token);

  const queryClient = useQueryClient();

  useEffect(() => {

    if (!token) {
      return;
    }

    let timeoutId: ReturnType<typeof setTimeout>;

    function clearSession() {

      if (useAuthStore.getState().token !== token) {
        return;
      }

      useAuthStore.getState().clearToken();

      void queryClient.cancelQueries();

      queryClient.clear();
    }

    const payload = decodeToken(token);

    if (!payload || !Number.isFinite(payload.exp)) {

      clearSession();

      return;
    }

    const expirationTime = payload.exp * 1000;

    function scheduleExpiration() {

      const remainingTime = expirationTime - Date.now();

      if (remainingTime <= 0) {

        clearSession();

        return;
      }

      timeoutId = setTimeout(
        scheduleExpiration,
        Math.min(remainingTime, 2147483647)
      );
    }

    scheduleExpiration();

    return () => {
      clearTimeout(timeoutId);
    };

  }, [token, queryClient]);
}