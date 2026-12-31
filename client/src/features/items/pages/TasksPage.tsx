import {
  Alert,
  Box,
  Button,
  Center,
  Group,
  Loader,
  Paper,
  Text,
  Title,
} from "@mantine/core";

import {
  IconAlertCircle,
  IconChevronLeft,
  IconChevronRight,
  IconInbox,
} from "@tabler/icons-react";

import { useSearchParams } from "react-router-dom";

import { useItems } from "../hooks/useItems";

import ItemsTable from "../components/ItemsTable";

import classes from "./TasksPage.module.css";

const PAGE_SIZE = 7;

export default function TasksPage() {

  const [searchParams, setSearchParams] =
    useSearchParams();

  const rawPage = Number(
    searchParams.get("page") ?? "0"
  );

  const page =
    Number.isSafeInteger(rawPage) && rawPage >= 0
      ? rawPage
      : 0;

  const {
    data,
    isPending,
    isError,
    error,
    isFetching,
    isPlaceholderData,
    refetch,
  } = useItems({
    page,
    size: PAGE_SIZE,
  });

  function changePage(newPage: number) {

    setSearchParams((previousParams) => {

      const params = new URLSearchParams(previousParams);

      params.set("page", String(newPage));

      return params;
    });
  }

  const startItem = data?.content.length
    ? data.page * data.size + 1
    : 0;

  const endItem = data?.content.length
    ? startItem + data.content.length - 1
    : 0;

  return (
    <Box className={classes.page}>

      {/* Page heading */}

      <div className={classes.heading}>

        <Title order={1} className={classes.title}>
          Tasks
        </Title>

        <Text className={classes.subtitle}>
          Browse tasks and join their discussions.
        </Text>

      </div>

      {/* Tasks list */}

      <Paper
        radius={12}
        withBorder
        className={classes.listCard}
        aria-busy={isFetching}
      >

        {/* Card heading */}

        <Group
          justify="space-between"
          className={classes.cardHeader}
        >

          <Title order={2} className={classes.cardTitle}>
            All tasks
          </Title>

          <Group gap="xs">

            {isFetching && !isPending && (
              <Loader size="xs" />
            )}

            <Text size="sm" c="dimmed">
              {data ? `${data.totalElements} ${data.totalElements === 1 ? "task" : "tasks"}` : ""}
            </Text>

          </Group>

        </Group>

        {/* Loading */}

        {isPending && (

          <Center mih={300}>
            <Loader role="status" aria-label="Loading tasks" />
          </Center>

        )}

        {/* Error */}

        {isError && (

          <Box p="lg">

            <Alert
              color="red"
              title="Unable to load tasks"
              icon={<IconAlertCircle size={18} />}
            >
              {error instanceof Error
                ? error.message
                : "Something went wrong."}
            </Alert>

            <Button
              mt="md"
              variant="light"
              onClick={() => refetch()}
            >
              Retry
            </Button>

          </Box>

        )}

        {/* Empty state */}

        {!isPending &&
          !isError &&
          data &&
          data.content.length === 0 && (

          <Center
            mih={300}
            role="status" className={classes.emptyState}
          >

            <IconInbox
              size={42}
              stroke={1.5}
              color="var(--app-text-muted)"
            />

            <Title order={3} size="md">
              {page === 0
                ? "No tasks available"
                : "No tasks on this page"}
            </Title>

            <Text size="sm" c="dimmed">
              {page === 0
                ? "Tasks will appear here when available."
                : "Return to an earlier page."}
            </Text>

          </Center>

        )}

        {/* Items table */}

        {!isPending &&
          !isError &&
          data &&
          data.content.length > 0 && (

          <ItemsTable items={data.content} />

        )}

        {/* Pagination */}

        {data && !isError && (

          <Group
            justify="space-between"
            className={classes.pagination}
          >

            <Text role="status" size="sm" c="dimmed">

              Showing {startItem}–{endItem} of{" "}
              {data.totalElements}

            </Text>

            <Group gap="sm">

              {page > 0 && (

                <Button
                  variant="default"
                  radius={8}
                  disabled={isPlaceholderData}
                  leftSection={
                    <IconChevronLeft size={16} />
                  }
                  onClick={() => changePage(page - 1)}
                >
                  Previous
                </Button>

              )}

              <Button
                variant="default"
                radius={8}
                disabled={
                  isPlaceholderData ||
                  data.last ||
                  page + 1 >= data.totalPages
                }
                rightSection={
                  <IconChevronRight size={16} />
                }
                onClick={() => changePage(page + 1)}
              >
                Next page
              </Button>

            </Group>

          </Group>

        )}

      </Paper>

    </Box>
  );
}