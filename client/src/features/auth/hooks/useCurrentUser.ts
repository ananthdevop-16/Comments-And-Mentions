import { useQuery } from "@tanstack/react-query";

import { getCurrentUser } from "../api/authApi";
import { useAuthStore } from "../store/authStore";
import { isTokenExpired } from "../utils/jwt";
import { ApiError } from "../../../api/errors";

export function useCurrentUser() {

  const token = useAuthStore(
    (state) => state.token
  );

  return useQuery({
    queryKey: ["auth", "me"],

    queryFn: getCurrentUser,

    enabled: !!token && !isTokenExpired(token), //the token must exist and not get expired

    staleTime: 60 * 1000,//This tells React Query how long the fetched data should be considered fresh.(1 min)

    retry: (failureCount, error) => {

      if (
        error instanceof ApiError &&
        (error.status === 401 || error.status === 403)
      ) {
        return false;
      }

      return failureCount < 2;
    },
  });
}