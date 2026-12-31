import { apiFetch } from "../../../api/client";
import type {
  NotificationTemplateResponse,
  UpdateNotificationTemplateRequest,
} from "../types";

export function getNotificationTemplate(templateName: string, signal?: AbortSignal) {
  return apiFetch<NotificationTemplateResponse>(
    `/notification-templates/by-name/${encodeURIComponent(templateName)}`,
    { signal }
  );
}

export function updateNotificationTemplate(
  templateName: string,
  { subject, body }: UpdateNotificationTemplateRequest
) {
  return apiFetch<NotificationTemplateResponse>(
    `/notification-templates/by-name/${encodeURIComponent(templateName)}`,
    { method: "PUT", body: JSON.stringify({ subject, body }) }
  );
}
