import { ActionIcon, Group, Table, Text, Tooltip } from "@mantine/core";
import { IconRefresh } from "@tabler/icons-react";
import dayjs from "dayjs";
import type { NotificationResponse } from "../types";
import NotificationStatusBadge from "./NotificationStatusBadge";
import classes from "./NotificationTable.module.css";

function timestamp(value: string | null) {
  if (!value || !dayjs(value).isValid()) return "—";
  const date = dayjs(value);
  return (
    <time dateTime={value}>
      {date.format("MMM D, YYYY")}<br />
      {date.format("HH:mm:ss")}
    </time>
  );
}

interface NotificationTableProps {
  rows: NotificationResponse[];
  onRetry: (row: NotificationResponse) => void;
  retryDisabled: boolean;
}

export default function NotificationTable({ rows, onRetry, retryDisabled }: NotificationTableProps) {
  return (
    <Table.ScrollContainer
      tabIndex={0}
      role="region"
      aria-label="Scrollable notification history"
      className={classes.scroller}
      minWidth={880}
      type="native"
    >
      <Table className={classes.table} aria-label="Notification history"
        horizontalSpacing="xs" verticalSpacing="sm" highlightOnHover>
        <Table.Thead>
          <Table.Tr>
            {["ID", "Recipient", "Status", "Attempts", "Created", "Sent", "Updated",
              "Comment ID", "Channel", "Last error"].map((title) => (
              <Table.Th key={title} scope="col">{title}</Table.Th>
            ))}
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {rows.map((row) => (
            <Table.Tr key={row.id}>
              <Table.Td>#{row.id}</Table.Td>
              <Table.Td className={classes.recipient}>
                <Text size="sm" fw={600}>{row.user.displayName}</Text>
                <Text size="xs" c="dimmed">@{row.user.username}</Text>
              </Table.Td>
              <Table.Td>
                <Group gap={4} wrap="nowrap">
                  <NotificationStatusBadge status={row.status} />
                  {row.status === "FAILED" && (
                    <Tooltip label="Retry notification" withArrow
                      events={{ hover: true, focus: true, touch: false }}>
                      <ActionIcon variant="subtle" size="md" radius="sm"
                        aria-label={`Retry notification #${row.id}`}
                        disabled={retryDisabled} onClick={() => onRetry(row)}>
                        <IconRefresh size={16} aria-hidden />
                      </ActionIcon>
                    </Tooltip>
                  )}
                </Group>
              </Table.Td>
              <Table.Td>{row.attempts}</Table.Td>
              <Table.Td>{timestamp(row.createdAt)}</Table.Td>
              <Table.Td>{timestamp(row.sentAt)}</Table.Td>
              <Table.Td>{timestamp(row.updatedAt)}</Table.Td>
              <Table.Td>#{row.commentId}</Table.Td>
              <Table.Td>{row.channel}</Table.Td>
              <Table.Td className={classes.error}>
                {row.lastError ? (
                  <Tooltip label={row.lastError} multiline withArrow
                    maw="min(360px, 85vw)" style={{ overflowWrap: "anywhere" }}
                    events={{ hover: true, focus: true, touch: true }}>
                    <Text size="sm" lineClamp={2} tabIndex={0}>{row.lastError}</Text>
                  </Tooltip>
                ) : "—"}
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </Table.ScrollContainer>
  );
}
