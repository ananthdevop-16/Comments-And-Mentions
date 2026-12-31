import { Table, Text } from "@mantine/core";
import dayjs from "dayjs";
import type { NotificationResponse } from "../types";
import NotificationStatusBadge from "./NotificationStatusBadge";
import classes from "./NotificationTable.module.css";

function timestamp(value: string | null) {
  if (!value || !dayjs(value).isValid()) return "—";
  return <time dateTime={value}>{dayjs(value).format("MMM D, YYYY HH:mm:ss")}</time>;
}

export default function NotificationTable({ rows }: { rows: NotificationResponse[] }) {
  return (
    <Table.ScrollContainer
      tabIndex={0}
      role="region"
      aria-label="Scrollable notification history"
      className={classes.scroller}
      minWidth={1080}
      type="native"
    >
      <Table className={classes.table} aria-label="Notification history"
        horizontalSpacing="md" verticalSpacing="md" highlightOnHover>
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
              <Table.Td><NotificationStatusBadge status={row.status} /></Table.Td>
              <Table.Td>{row.attempts}</Table.Td>
              <Table.Td>{timestamp(row.createdAt)}</Table.Td>
              <Table.Td>{timestamp(row.sentAt)}</Table.Td>
              <Table.Td>{timestamp(row.updatedAt)}</Table.Td>
              <Table.Td>#{row.commentId}</Table.Td>
              <Table.Td>{row.channel}</Table.Td>
              <Table.Td className={classes.error}>{row.lastError || "—"}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </Table.ScrollContainer>
  );
}
