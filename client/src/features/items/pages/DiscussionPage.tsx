import {
  Alert,
  Box,
  Button,
  Center,
  Group,
  Loader,
  Paper,
  Stack,
  Text,
  Title,
} from "@mantine/core";

import {
  IconAlertCircle,
  IconChevronLeft,
  IconMessageCircle,
} from "@tabler/icons-react";

import {
  Link,
  useLocation,
  useParams,
} from "react-router-dom";

import { useCallback, useEffect, useMemo, useState } from "react";

import type { ItemResponse } from "../types";

import type { CommentResponse } from "../../comments/types";
import { useRootThread } from "../../comments/hooks/useRootThread";
import { containsComment } from "../../comments/utils/commentTree";
import { useInfiniteComments } from "../../comments/hooks/useInfiniteComments";

import { useOptimisticComments } from "../../comments/hooks/useOptimisticComments";

import { useCurrentUser } from "../../auth/hooks/useCurrentUser";

import { useItemDetails } from "../hooks/useItemDetails";

import CommentComposer from "../../comments/components/CommentComposer";

import CommentThread from "../../comments/components/CommentThread";

import DeleteCommentModal from "../../comments/components/DeleteCommentModal";

import classes from "./DiscussionPage.module.css";

interface DiscussionLocationState {
  item?: ItemResponse;
}

export default function DiscussionPage() {

  const {
    itemType = "",
    itemId = "",
  } = useParams();

  const numericItemId = Number(itemId);

  const location = useLocation();

  const rawId = new URLSearchParams(location.search).get("commentId");
  const id = Number(rawId);
  const targetId =
    rawId !== null && /^\d+$/.test(rawId) && Number.isSafeInteger(id) && id > 0
      ? id
      : undefined;

  const locationState =
    location.state as DiscussionLocationState | null;

  const selectedItem = locationState?.item;

  // Initial item information from navigation state

  const initialItem =

    selectedItem &&

    selectedItem.id === numericItemId &&

    selectedItem.type.toLowerCase() ===
      itemType.toLowerCase()

      ? selectedItem
      : undefined;

  // Retrieve updated item information

  const {
    data: item,
    isFetching: isFetchingItem,
    isError: isItemError,
    refetch: refetchItem,
  } = useItemDetails(

    itemType,
    numericItemId,
    initialItem

  );

  // Retrieve comment threads

  const {
    data,
    isPending,
    isError,
    error,
    hasNextPage,
    fetchNextPage,
    isFetchingNextPage,
    isFetching,
    isFetchNextPageError,
    refetch,
  } = useInfiniteComments(

    itemType,
    numericItemId

  );

  // const serverComments = useMemo(
  //   () => data?.pages.flatMap((page) => page.content) ?? [],
  //   [data]
  // );

  // const found = useMemo(
  //   () => targetId !== undefined && containsComment(serverComments, targetId),
  //   [serverComments, targetId]
  // );
  // const searching = targetId !== undefined && !found;

  // useEffect(() => {
  //   if (searching && hasNextPage && !isFetching && !isError) {
  //     void fetchNextPage({ cancelRefetch: false });
  //   }
  // }, [searching, hasNextPage, isFetching, isError, fetchNextPage, data]);
  const paginatedComments = useMemo(
    () => data?.pages.flatMap((page) => page.content) ?? [],
    [data]
  );

  const foundInPages = useMemo(
    () =>
      targetId !== undefined &&
      containsComment(paginatedComments, targetId),
    [paginatedComments, targetId]
  );

  const rootThreadQuery = useRootThread(
    itemType,
    numericItemId,
    targetId,
    foundInPages
  );

  const targetThread = rootThreadQuery.data;

  const serverComments = useMemo(() => {

    if (foundInPages || !targetThread) {
      return paginatedComments;
    }

    return [
      targetThread,
      ...paginatedComments.filter(
        (comment) => comment.id !== targetThread.id
      ),
    ];

  }, [paginatedComments, targetThread, foundInPages]);

  //check whether the target is finally available
  const found =
    targetId !== undefined &&
    containsComment(serverComments, targetId);

  //Check whether the search is still running
  const searching =
    targetId !== undefined &&
    !found &&
    rootThreadQuery.isFetching;

  const itemCode =
    `${itemType.toUpperCase()}-${numericItemId}`;

  const totalThreads =
    data?.pages[0]?.totalElements;

  // Current authenticated user

  const { data: currentUser } = useCurrentUser();

  // Combine server comments and optimistic comments

  const comments = useOptimisticComments(
    itemType,
    numericItemId,
    serverComments,
    currentUser
  );

  // Comment action states

  const [activeReplyId, setActiveReplyId] =
    useState<number | null>(null);

  const [activeEditId, setActiveEditId] =
    useState<number | null>(null);

  const [commentToDelete, setCommentToDelete] =
    useState<CommentResponse | null>(null);

  // Reply handler

  const handleReply = useCallback(
    (comment: CommentResponse) => {

      setActiveEditId(null);

      setActiveReplyId((previous) =>
        previous === comment.id
          ? null
          : comment.id
      );

    },
    []
  );

  // Close reply composer

  const closeReplyComposer = useCallback(() => {

    setActiveReplyId(null);

  }, []);

  // Edit handler

  const handleEdit = useCallback(
    (comment: CommentResponse) => {

      setActiveReplyId(null);

      setActiveEditId(comment.id);

    },
    []
  );

  // Close comment editor

  const closeEditComposer = useCallback(
    (commentId: number) => {

      setActiveEditId((previous) =>
        previous === commentId
          ? null
          : previous
      );

    },
    []
  );

  // Delete handler

  const handleDelete = useCallback(
    (comment: CommentResponse) => {

      setActiveReplyId(null);

      setActiveEditId(null);

      setCommentToDelete(comment);

    },
    []
  );

  // Close delete confirmation modal

  function closeDeleteModal() {
    const id = commentToDelete?.id;
    setCommentToDelete(null);
    // The modal unmounts on close and deletion can remove its trigger.
    requestAnimationFrame(() => {
      const target = document.getElementById(`delete-comment-${id}`)
        ?? document.getElementById(`comment-${id}`)
        ?? document.getElementById("main-content");
      target?.focus({ preventScroll: true });
    });
  }

  // Conditional return after all hooks

  if (
    !itemType ||
    !Number.isSafeInteger(numericItemId) ||
    numericItemId <= 0
  ) {
    return (
      <Alert color="red" title="Invalid item">
        The requested task is invalid.
      </Alert>
    );
  }

  return (

    <Box className={classes.page}>

      {/* Back navigation */}

      <Link
        to="/tasks"
        className={classes.backLink}
      >
        <IconChevronLeft size={16} />
        All tasks
      </Link>

      {/* Task heading */}

      <div className={classes.taskHeading}>

        <Text className={classes.itemCode}>
          {itemCode}
        </Text>

        <Title
          order={1}
          className={classes.taskTitle}
        >
          {item?.title ?? itemCode}
        </Title>

      </div>

      {/* Discussion heading */}

      <div className={classes.discussionHeading}>

        <Title order={2} size={20}>
          Discussion
        </Title>

        <Group gap="xs" mt={6}>

          <Text size="sm" c="dimmed">

            {item?.commentCount !== undefined

              ? `${item.commentCount} comments`

              : totalThreads !== undefined

                ? `${totalThreads} threads`

                : isError
                  ? "Comment count unavailable"
                  : "Loading discussion..."}

            {" · Newest activity first"}

          </Text>

          {isFetchingItem && (
            <Loader size="xs" />
          )}

        </Group>

      </div>

      {/* Main discussion layout */}

      <div className={classes.discussionLayout}>

        <Paper
          withBorder
          radius={12}
          className={classes.discussionPanel}
        >

          {/* Top-level comment composer */}

          <CommentComposer
            itemType={itemType}
            itemId={numericItemId}
          />

          {/* Loading state */}

          {isPending && (

            <Center mih={200}>
              <Loader role="status" aria-label="Loading comments" />
            </Center>

          )}

          {/* Initial loading error */}

          {isError && !data && (

            <Stack mt="lg">

              <Alert
                color="red"
                icon={<IconAlertCircle size={18} />}
                title="Unable to load comments"
              >

                {error instanceof Error
                  ? error.message
                  : "Something went wrong."}

              </Alert>

              <Button
                variant="light"
                onClick={() => refetch()}
              >
                Retry
              </Button>

            </Stack>

          )}

          {rawId !== null && targetId === undefined && (
            <Alert color="yellow" mt="md">
              The comment link has an invalid comment ID.
            </Alert>
          )}
          {searching && data && !isError && (
            hasNextPage || isFetching ? (
              <Text size="sm" c="dimmed" mt="md" role="status">
                Looking for the linked comment?
              </Text>
            ) : (
              <Alert color="yellow" mt="md">
                The linked comment is unavailable in this discussion.
              </Alert>
            )
          )}

          {/* Empty state */}

          {data && !isError && !searching && comments.length === 0 && (

            <Center mih={220} role="status">

              <Stack align="center" gap="xs">

                <IconMessageCircle
                  size={42}
                  stroke={1.5}
                  color="var(--app-text-muted)"
                />

                <Title order={3} size="md">
                  No comments yet
                </Title>

                <Text c="dimmed" size="sm">
                  Start the conversation.
                </Text>

              </Stack>

            </Center>

          )}

          {/* Recursive comment threads */}

          {currentUser && comments.length > 0 && (

            <CommentThread

              comments={comments}
              focusCommentId={found ? targetId : undefined}

              currentUserId={currentUser.id}

              itemType={itemType}

              itemId={numericItemId}

              activeReplyId={activeReplyId}

              onReply={handleReply}

              onCloseReply={closeReplyComposer}

              activeEditId={activeEditId}

              onEdit={handleEdit}

              onCloseEdit={closeEditComposer}

              onDelete={handleDelete}

            />

          )}

          {/* Additional loading error */}

          {isError && data && (

            <Alert color="red" mt="md">
              {isFetchNextPageError
                ? "Unable to load more threads."
                : "Unable to refresh comment threads."}
              <Button
                ml="sm"
                variant="light"
                loading={isFetching}
                onClick={() => isFetchNextPageError ? fetchNextPage({ cancelRefetch: false }) : refetch()}
              >
                Retry
              </Button>
            </Alert>

          )}

          {/* Load more threads */}

          {hasNextPage && !isError && !searching && (

            <Center mt="lg">

              <Button
                variant="subtle"
                loading={isFetchingNextPage}
                disabled={isFetching}
                onClick={() => fetchNextPage({ cancelRefetch: false })}
              >
                Load more threads
              </Button>

            </Center>

          )}

        </Paper>

        {/* Item information card */}

        <Paper
          withBorder
          radius={10}
          className={classes.itemDetails}
        >

          <Title order={3} size="md" mb="lg">
            Item details
          </Title>

          <Stack gap="lg">

            {/* Item type */}

            <Box>

              <Text size="xs" c="dimmed">
                Type
              </Text>

              <Text
                size="sm"
                fw={500}
                tt="capitalize"
              >
                {itemType}
              </Text>

            </Box>

            {/* Item ID */}

            <Box>

              <Text size="xs" c="dimmed">
                Item ID
              </Text>

              <Text size="sm" fw={500}>
                {numericItemId}
              </Text>

            </Box>

            {/* Latest comment count */}

            <Box>

              <Text size="xs" c="dimmed">

                {item?.commentCount !== undefined
                  ? "Comments"
                  : "Threads"}

              </Text>

              <Group gap="xs">

                <Text size="sm" fw={500}>

                  {item?.commentCount ??
                    totalThreads ??
                    "—"}

                </Text>



              </Group>

              {isItemError && (

                <Stack gap="xs" mt="xs">
                  <Text size="xs" c="dimmed" role="status">Unable to refresh item details.</Text>
                  <Button variant="default" size="xs" loading={isFetchingItem}
                    onClick={() => refetchItem()}>Retry item details</Button>
                </Stack>

              )}

            </Box>

          </Stack>

        </Paper>

      </div>

      {/* Delete confirmation modal */}

      {commentToDelete && (

        <DeleteCommentModal

          key={commentToDelete.id}

          comment={commentToDelete}

          itemType={itemType}

          itemId={numericItemId}

          onClose={closeDeleteModal}

        />

      )}

    </Box>

  );
}