import { apiFetch } from "../../../api/client";
import type { NotificationFilters, NotificationPage, NotificationStatistics, StatisticsFilters } from "../types";

export function retryNotification(notificationId: number): Promise<void> {
  return apiFetch<void>(`/notifications/${notificationId}/retry`, { method: "POST" });
}

function scopeParams({ userId, from, to }: StatisticsFilters) {
  const params = new URLSearchParams();
  if (userId !== undefined) params.set("userId", String(userId));
  if (from) params.set("from", from);
  if (to) params.set("to", to);
  return params;
}

export function getNotificationStatistics(filters: StatisticsFilters, signal?: AbortSignal) {
  const query = scopeParams(filters).toString();
  return apiFetch<NotificationStatistics>(
    query ? `/notifications/statistics?${query}` : "/notifications/statistics",
    { signal }
  );
}

export function getNotifications(
  filters: NotificationFilters = {},
  signal?: AbortSignal
): Promise<NotificationPage> {
  const params = scopeParams(filters);
  const { status, page, size } = filters;
  if (status) params.set("status", status);
  if (page !== undefined) params.set("page", String(page));
  if (size !== undefined) params.set("size", String(size));

  const query = params.toString();
  return apiFetch<NotificationPage>(
    query ? `/notifications?${query}` : "/notifications",
    { signal }
  );
}
