import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ApiError } from "../../../api/errors";
import { useCurrentUser } from "../../auth/hooks/useCurrentUser";
import { useAuthStore } from "../../auth/store/authStore";
import { isTokenExpired } from "../../auth/utils/jwt";
import { updateNotificationTemplate } from "../api/templatesApi";
import type { UpdateNotificationTemplateRequest } from "../types";
import { templateKeys } from "./templateKeys";

export function useUpdateNotificationTemplate(templateName: string) {
  const queryClient = useQueryClient();
  const token = useAuthStore((state) => state.token);
  const user = useCurrentUser();

  return useMutation({
    mutationFn: (request: UpdateNotificationTemplateRequest) => {
      if (!token || token !== useAuthStore.getState().token || isTokenExpired(token)) {
        throw new ApiError("Sign in to update templates.", 401);
      }
      if (!user.isSuccess || user.data.role !== "ADMIN") {
        throw new ApiError("Administrator access is required.", 403);
      }
      if (!templateName.trim()) {
        throw new ApiError("Invalid template name.", 400);
      }
      return updateNotificationTemplate(templateName, request);
    },
    retry: false,
    onSuccess: async (saved) => {
      // An older GET must not overwrite the server-confirmed update.
      const queryKey = templateKeys.detail(templateName);
      await queryClient.cancelQueries({ queryKey, exact: true });
      if (token === useAuthStore.getState().token) {
        queryClient.setQueryData(queryKey, saved);
      }
    },
  });
}
