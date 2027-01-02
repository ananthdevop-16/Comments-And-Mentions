import { Alert, Button, RingProgress, Skeleton, UnstyledButton } from "@mantine/core";
import type { NotificationStatistics, NotificationStatus } from "../types";
import classes from "./NotificationDashboard.module.css";

const metrics = [
  { status: "SENT", label: "Sent", color: "var(--mantine-color-teal-6)" },
  { status: "QUEUED", label: "Queued", color: "var(--mantine-color-yellow-6)" },
  { status: "FAILED", label: "Failed", color: "var(--mantine-color-red-6)" },
] as const;

interface Props {
  data?: NotificationStatistics;
  status?: NotificationStatus;
  onSelect: (status?: NotificationStatus) => void;
  onRefresh: () => void;
  isError: boolean;
  isFetching: boolean;
}

export default function NotificationDashboard({
  data, status, onSelect, onRefresh, isError, isFetching,
}: Props) {
  if (isError) {
    return (
      <Alert color="red" mb="md" title="Unable to load notification statistics">
        <Button variant="light" size="xs" loading={isFetching} onClick={onRefresh}>
          Retry statistics
        </Button>
      </Alert>
    );
  }
  if (!data) {
    return <Skeleton height={92} radius={12} mb="md" role="status" aria-label="Loading notification statistics" />;
  }

  const { totalCount, statusCounts } = data;
  const share = (key: NotificationStatus) => totalCount ? statusCounts[key] / totalCount * 100 : 0;
  const percentages = {
    SENT: data.sentPercentage,
    QUEUED: share("QUEUED"),
    FAILED: data.failedPercentage,
  };

  return (
    <section className={classes.dashboard} aria-label="Notification statistics">
      <UnstyledButton className={classes.card} aria-pressed={!status} onClick={() => onSelect()}>
        <span>
          <span className={classes.label}>Total</span>
          <strong>{totalCount.toLocaleString()}</strong>
        </span>
        <RingProgress size={64} thickness={7} aria-hidden
          sections={metrics.map(({ status, color }) => ({ value: share(status), color }))} />
      </UnstyledButton>
      {metrics.map(({ status: key, label, color }) => (
        <UnstyledButton key={key} className={classes.card} aria-pressed={status === key}
          onClick={() => onSelect(key)}>
          <span>
            <span className={classes.label}>
              <span className={classes.dot} style={{ backgroundColor: color }} />
              {label}
            </span>
            <strong>{statusCounts[key].toLocaleString()}</strong>
          </span>
          <span className={classes.percentage}>
            {percentages[key].toLocaleString(undefined, { maximumFractionDigits: 2 })}%
          </span>
        </UnstyledButton>
      ))}
    </section>
  );
}
