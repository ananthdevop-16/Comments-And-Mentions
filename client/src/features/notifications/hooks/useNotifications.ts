import { keepPreviousData, skipToken, useQuery } from "@tanstack/react-query";

import { ApiError } from "../../../api/errors";
import { useCurrentUser } from "../../auth/hooks/useCurrentUser";
import { useAuthStore } from "../../auth/store/authStore";
import { isTokenExpired } from "../../auth/utils/jwt";
import { getNotifications } from "../api/notificationsApi";
import type { NotificationFilters } from "../types";
import { notificationKeys } from "./notificationKeys";

export function useCanReadNotifications() {
  const token = useAuthStore((state) => state.token);
  const user = useCurrentUser();
  return (
    !!token && !isTokenExpired(token) &&
    user.isSuccess && user.data.role === "ADMIN"
  );
}

export function retryNotificationQuery(failureCount: number, error: Error) {
  if (error instanceof ApiError && (error.status === 401 || error.status === 403)) {
    return false;
  }
  return failureCount < 2;
}

export function useNotifications(filters: NotificationFilters = {}, statisticsPolling = false) {
  const canRead = useCanReadNotifications();

  return useQuery({
    // A disabled query can still expose cached data under an active list key.
    queryKey: canRead ? notificationKeys.list(filters) : notificationKeys.disabled,
    queryFn: canRead
      ? ({ queryKey, signal }) => getNotifications(queryKey[2], signal)
      : skipToken,
    placeholderData: canRead ? keepPreviousData : undefined,
    staleTime: 30 * 1000,
    refetchInterval: (query) =>
      !statisticsPolling && canRead && query.state.status === "success" &&
      query.state.data?.content.some((row) => row.status === "QUEUED")
        ? 5000
        : false,
    retry: retryNotificationQuery,
  });
}
