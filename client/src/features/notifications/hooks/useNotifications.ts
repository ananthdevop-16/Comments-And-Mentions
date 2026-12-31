import { keepPreviousData, skipToken, useQuery } from "@tanstack/react-query";

import { ApiError } from "../../../api/errors";
import { useCurrentUser } from "../../auth/hooks/useCurrentUser";
import { useAuthStore } from "../../auth/store/authStore";
import { isTokenExpired } from "../../auth/utils/jwt";
import { getNotifications } from "../api/notificationsApi";
import type { NotificationFilters } from "../types";
import { notificationKeys } from "./notificationKeys";

export function useNotifications(filters: NotificationFilters = {}) {
  const token = useAuthStore((state) => state.token);
  const user = useCurrentUser();
  const canRead =
    !!token && !isTokenExpired(token) &&
    user.isSuccess && user.data.role === "ADMIN";

  return useQuery({
    // A disabled query can still expose cached data under an active list key.
    queryKey: canRead ? notificationKeys.list(filters) : notificationKeys.disabled,
    queryFn: canRead
      ? ({ queryKey, signal }) => getNotifications(queryKey[2], signal)
      : skipToken,
    placeholderData: canRead ? keepPreviousData : undefined,
    staleTime: 30 * 1000,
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
