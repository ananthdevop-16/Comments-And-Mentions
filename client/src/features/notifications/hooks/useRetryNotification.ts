import { notifications } from "@mantine/notifications";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ApiError } from "../../../api/errors";
import { retryNotification } from "../api/notificationsApi";
import { notificationKeys } from "./notificationKeys";

function retryErrorMessage(error: Error) {
  if (!(error instanceof ApiError)) {
    return "Could not confirm the retry. Refresh the history before trying again.";
  }
  switch (error.status) {
    case 404:
      return "This notification no longer exists.";
    case 409:
      return "Only failed notifications can be retried. The status has changed.";
    case 422:
      return `This notification is no longer eligible for retry. ${error.message}`;
    default:
      return error.message || "Unable to retry this notification.";
  }
}

export function useRetryNotification() {
  const queryClient = useQueryClient();
  const refreshHistory = () =>
    queryClient.invalidateQueries({ queryKey: notificationKeys.all });

  return useMutation({
    mutationFn: retryNotification,
    retry: false,
    onSuccess: () => {
      notifications.show({
        message: "Notification queued for retry",
        color: "green",
        role: "status",
        closeButtonProps: { "aria-label": "Dismiss notification" },
      });
      return refreshHistory();
    },
    onError: (error) => {
      notifications.show({
        message: retryErrorMessage(error),
        color: "red",
        role: "alert",
        closeButtonProps: { "aria-label": "Dismiss notification" },
      });
      if (error instanceof ApiError && (error.status === 404 || error.status === 409)) {
        return refreshHistory();
      }
    },
  });
}
