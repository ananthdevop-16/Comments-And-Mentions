import type { PageResponse } from "../../api/types";
import type { MentionUser } from "../mentions/types";

export const statuses = ["QUEUED", "SENT", "FAILED"] as const;
export type NotificationStatus = typeof statuses[number];

export interface NotificationStatistics {
  totalCount: number;
  statusCounts: Record<NotificationStatus, number>;
  sentPercentage: number;
  failedPercentage: number;
}

export type StatisticsFilters = Pick<NotificationFilters, "userId" | "from" | "to">;

export interface NotificationResponse {
  id: number;
  commentId: number;
  user: MentionUser;
  channel: "EMAIL";
  status: NotificationStatus;
  attempts: number;
  lastError: string | null;
  createdAt: string;
  updatedAt: string;
  sentAt: string | null;
}

export interface NotificationFilters {
  userId?: number;
  status?: NotificationStatus;
  /** Inclusive creation time, as an ISO 8601 instant. */
  from?: string;
  /** Exclusive creation time, as an ISO 8601 instant. */
  to?: string;
  page?: number;
  size?: number;
}

export type NotificationPage = Pick<
  PageResponse<NotificationResponse>,
  "content" | "page" | "size" | "totalElements" | "totalPages"
> & { hasNext: boolean };
