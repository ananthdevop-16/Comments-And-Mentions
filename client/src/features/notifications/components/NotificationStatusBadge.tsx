import { Badge } from "@mantine/core";
import type { NotificationStatus } from "../types";

const colors = {
  QUEUED: "var(--app-warning)",
  SENT: "var(--app-success)",
  FAILED: "var(--app-danger)",
};

export default function NotificationStatusBadge({ status }: { status: NotificationStatus }) {
  return (
    <Badge variant="light" color={colors[status]} c={colors[status]} radius="sm" miw="max-content">
      {status}
    </Badge>
  );
}
