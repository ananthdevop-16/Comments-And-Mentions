import type { NotificationFilters } from "../types";

export const notificationKeys = {
  all: ["notifications"] as const,
  disabled: ["notifications", "disabled"] as const,
  list: (filters: NotificationFilters) =>
    [...notificationKeys.all, "list", { ...filters }] as const,
};
