import { useState } from "react";
import { useLocation, useSearchParams } from "react-router-dom";
import {
  Alert, Button, Center, Group, Loader, Pagination, Paper, Select, Text, Title,
} from "@mantine/core";
import { IconRefresh } from "@tabler/icons-react";
import dayjs from "dayjs";
import { statuses, type NotificationFilters as QueryFilters } from "../types";
import NotificationFilters, { type FilterValues } from "../components/NotificationFilters";
import NotificationTable from "../components/NotificationTable";
import { useNotifications } from "../hooks/useNotifications";
import classes from "./NotificationHistoryPage.module.css";

const sizes = ["5","10", "20", "50", "100"];

function validDate(date: string) {
  return !date || dayjs(date).format("YYYY-MM-DD") === date;
}

export default function NotificationHistoryPage() {
  const [params, setParams] = useSearchParams();
  const location = useLocation();
  const [recipient, setRecipient] = useState<{ id: string; label?: string }>();
  const status = statuses.find((value) => value === params.get("status"));
  const userId = params.get("userId") ?? "";
  const from = params.get("from") ?? "";
  const to = params.get("to") ?? "";
  const page = Number(params.get("page") ?? 1);
  const size = params.get("size") ?? "5";
  const invalid =
    (!!params.get("status") && !status) ||
    (!!userId && (!Number.isSafeInteger(Number(userId)) || Number(userId) <= 0)) ||
    !validDate(from) || !validDate(to) || (from && to && from > to) ||
    !Number.isInteger(page) || page < 1 || page > 2147483648 || !sizes.includes(size);

  function apply(values: FilterValues, label?: string) {
    setRecipient({ id: values.userId, label });
    const next = new URLSearchParams();
    for (const [key, value] of Object.entries(values)) {
      if (value) next.set(key, value);
    }
    if (sizes.includes(size)) next.set("size", size);
    setParams(next);
  }

  function paginate(nextPage: number, nextSize = size) {
    const next = new URLSearchParams(params);
    next.set("page", String(nextPage));
    next.set("size", nextSize);
    setParams(next);
  }

  return (
    <>
      <Title order={1} className={classes.title}>Notification history</Title>
      <Text className={classes.subtitle}>Review email delivery status and failed attempts.</Text>
      <Paper withBorder radius={12} className={classes.panel} p={{ base: "md", sm: "lg" }} mb="lg">
        <NotificationFilters key={location.key}
          recipientLabel={recipient?.id === userId ? recipient.label : undefined}
          initial={{ status: status ?? "", userId, from, to }}
          onApply={apply} onReset={() => setParams({})} />
      </Paper>
      {invalid ? (
        <Alert color="red">Invalid filters or page. Update or reset the filters to continue.</Alert>
      ) : (
        <HistoryResults
          filters={{
            status,
            userId: userId ? Number(userId) : undefined,
            from: from ? dayjs(from).startOf("day").toISOString() : undefined,
            // Advance a local calendar day before converting to UTC, including across DST.
            to: to ? dayjs(to).add(1, "day").startOf("day").toISOString() : undefined,
            page: page - 1,
            size: Number(size),
          }}
          paginate={paginate}
        />
      )}
    </>
  );
}

interface ResultsProps {
  filters: QueryFilters & { page: number; size: number };
  paginate: (page: number, size?: string) => void;
}

function HistoryResults({ filters, paginate }: ResultsProps) {
  const { data, isPending, isFetching, isError, isPlaceholderData, refetch } =
    useNotifications(filters);

  return (
    <Paper withBorder radius={12} className={classes.panel} aria-busy={isFetching}>
      <Group justify="space-between" p={{ base: "md", sm: "lg" }}>
        <Group gap="sm" aria-live="polite">
          <Title order={2} size={20}>
            {data
              ? data.totalElements.toLocaleString() +
                (data.totalElements === 1 ? " notification" : " notifications")
              : "Notifications"}
          </Title>
          {isFetching && data && <Loader size="xs" />}
        </Group>
        {!isError && (
          <Button variant="default" leftSection={<IconRefresh aria-hidden size={16} />}
            disabled={isFetching} onClick={() => refetch()}>Refresh</Button>
        )}
      </Group>
      {isPending && <Center mih={200}><Loader role="status" aria-label="Loading notification history" /></Center>}
      {isError && (
        <Alert color="red" m="lg" title="Unable to load notification history">
          {data && <Text size="sm">Showing the last available results.</Text>}
          <Button mt="sm" variant="light" loading={isFetching} onClick={() => refetch()}>
            Retry
          </Button>
        </Alert>
      )}
      {data && (
        <>
          {data.content.length ? (
            <NotificationTable rows={data.content} />
          ) : !isError && !isPlaceholderData && (
            <Center mih={180} role="status">
              {filters.page > 0 ? (
                <Group justify="center">
                  <Text c="dimmed">No notifications on this page.</Text>
                  <Button variant="light" onClick={() => paginate(1)}>Return to first page</Button>
                </Group>
              ) : (
                <Text c="dimmed">No matching notifications. Try changing or resetting the filters.</Text>
              )}
            </Center>
          )}
          <Group className={classes.footer} justify="space-between">
            <Group gap="xs">
              <Text size="sm" c="dimmed">Rows per page</Text>
              <Select aria-label="Rows per page" w={88} data={sizes} allowDeselect={false}
                value={String(filters.size)} onChange={(value) => value && paginate(1, value)} />
            </Group>
            {data.totalPages > 1 && filters.page < data.totalPages && (
              <Pagination size="sm" gap={4} siblings={0} total={data.totalPages}
                getControlProps={(control) => ({ "aria-label": "Go to " + control + " page" })}
                getItemProps={(page) => ({ "aria-label": "Page " + page })}
                disabled={isPlaceholderData} value={filters.page + 1}
                onChange={(value) => paginate(value)} />
            )}
          </Group>
        </>
      )}
    </Paper>
  );
}
