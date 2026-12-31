import {
  useMutation,
  useQueryClient,
} from "@tanstack/react-query";

import { login } from "../api/authApi";
import { useAuthStore } from "../store/authStore";
import type { LoginRequest } from "../types";

export function useLogin() {

  const queryClient = useQueryClient();

  const setToken = useAuthStore(
    (state) => state.setToken
  );

  return useMutation({
    mutationFn: (credentials: LoginRequest) =>
      login(credentials),

    onSuccess: async (response) => {

      await queryClient.cancelQueries();

      queryClient.removeQueries();

      setToken(response.accessToken);
    },
  });
}