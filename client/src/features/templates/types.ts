export interface NotificationTemplateResponse {
  id: number;
  name: string;
  subject: string;
  body: string;
}

export interface UpdateNotificationTemplateRequest {
  subject: string;
  body: string;
}
