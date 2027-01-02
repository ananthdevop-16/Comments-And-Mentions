import type { NotificationFilters, StatisticsFilters } from "../types";

export const notificationKeys = {
  all: ["notifications"] as const,
  disabled: ["notifications", "disabled"] as const,
  statisticsDisabled: ["notifications", "statistics-disabled", {}] as const,
  statistics: ({ userId, from, to }: StatisticsFilters) =>
    [...notificationKeys.all, "statistics", { userId, from, to }] as const,
  lists: ["notifications", "list"] as const,
  list: (filters: NotificationFilters) =>
    [...notificationKeys.lists, { ...filters }] as const,
};
