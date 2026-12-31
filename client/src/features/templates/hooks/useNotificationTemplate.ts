import { skipToken, useQuery } from "@tanstack/react-query";
import { ApiError } from "../../../api/errors";
import { useCurrentUser } from "../../auth/hooks/useCurrentUser";
import { useAuthStore } from "../../auth/store/authStore";
import { isTokenExpired } from "../../auth/utils/jwt";
import { getNotificationTemplate } from "../api/templatesApi";
import { templateKeys } from "./templateKeys";

export function useNotificationTemplate(templateName: string) {
  const token = useAuthStore((state) => state.token);
  const user = useCurrentUser();
  const canRead =
    templateName.trim().length > 0 &&
    !!token && !isTokenExpired(token) &&
    user.isSuccess && user.data.role === "ADMIN";

  return useQuery({
    queryKey: canRead ? templateKeys.detail(templateName) : templateKeys.disabled,
    queryFn: canRead
      ? ({ signal }) => getNotificationTemplate(templateName, signal)
      : skipToken,
    staleTime: 30_000,
    retry: (failureCount, error) => {
      if (error instanceof ApiError && [401, 403, 404].includes(error.status)) {
        return false;
      }
      return failureCount < 2;
    },
  });
}
