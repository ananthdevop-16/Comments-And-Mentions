import { useEffect, useRef } from "react";
import { skipToken, useQuery, useQueryClient } from "@tanstack/react-query";
import { getNotificationStatistics } from "../api/notificationsApi";
import type { StatisticsFilters } from "../types";
import { notificationKeys } from "./notificationKeys";
import { retryNotificationQuery, useCanReadNotifications } from "./useNotifications";

export function useNotificationStatistics(filters: StatisticsFilters, enabled: boolean) {
  const client = useQueryClient();
  const canRead = useCanReadNotifications() && enabled;
  const query = useQuery({
    queryKey: canRead ? notificationKeys.statistics(filters) : notificationKeys.statisticsDisabled,
    queryFn: canRead
      ? ({ queryKey, signal }) => getNotificationStatistics(queryKey[2], signal)
      : skipToken,
    staleTime: 30_000,
    retry: retryNotificationQuery,
    refetchInterval: ({ state }) =>
      state.status === "success" && state.data?.statusCounts.QUEUED ? 5000 : false,
  });

  const { dataUpdatedAt, isSuccess } = query;
  const polling = isSuccess && query.data.statusCounts.QUEUED > 0;
  const wasQueued = useRef(false);
  useEffect(() => {
    // Refresh even a filtered list with no queued rows, including the last poll at zero.
    if (isSuccess && wasQueued.current) {
      void client.invalidateQueries({ queryKey: notificationKeys.lists }, { cancelRefetch: !polling });
    }
    wasQueued.current = polling;
  }, [client, dataUpdatedAt, isSuccess, polling]);

  return query;
}
