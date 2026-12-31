import { apiFetch } from "../../../api/client";
import type { NotificationFilters, NotificationPage } from "../types";

export function getNotifications(
  filters: NotificationFilters = {},
  signal?: AbortSignal
): Promise<NotificationPage> {
  const params = new URLSearchParams();
  const { userId, status, from, to, page, size } = filters;

  if (userId !== undefined) params.set("userId", String(userId));
  if (status) params.set("status", status);
  if (from) params.set("from", from);
  if (to) params.set("to", to);
  if (page !== undefined) params.set("page", String(page));
  if (size !== undefined) params.set("size", String(size));

  const query = params.toString();
  return apiFetch<NotificationPage>(
    query ? `/notifications?${query}` : "/notifications",
    { signal }
  );
}
