import { useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";

import { useAuthStore } from "../store/authStore";

export function useLogout() {

  const queryClient = useQueryClient();

  const navigate = useNavigate();

  const clearToken = useAuthStore(
    (state) => state.clearToken
  );

  return async function logout() {

    clearToken();

    await queryClient.cancelQueries();

    queryClient.clear();

    navigate("/login", {
      replace: true,
    });
  };
}