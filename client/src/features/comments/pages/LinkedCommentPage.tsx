import { useMemo } from "react";
import {
  Alert,
  Button,
  Center,
  Loader,
  Paper,
  Stack,
  Text,
  Title,
} from "@mantine/core";

import {
  Link,
  useParams,
} from "react-router-dom";

import { IconChevronLeft } from "@tabler/icons-react";

import { useCommentThread } from "../hooks/useCommentThread";

import { useCurrentUser } from "../../auth/hooks/useCurrentUser";

import { containsComment } from "../utils/commentTree";

import CommentThread from "../components/CommentThread";

import classes from "./LinkedCommentPage.module.css";

const noAction = () => {};

export default function LinkedCommentPage() {

  const { commentId = "" } = useParams();

  const numericCommentId = Number(commentId);

  const { data: currentUser } = useCurrentUser();

  const {
    data: thread,
    isPending,
    isError,
    error,
    refetch,
  } = useCommentThread(numericCommentId);

  const comments = useMemo(() => thread ? [thread] : [], [thread]);
  const hasTarget = useMemo(
    () => containsComment(comments, numericCommentId),
    [comments, numericCommentId]
  );

  if (
    !Number.isSafeInteger(numericCommentId) ||
    numericCommentId <= 0
  ) {
    return (
      <Alert color="red">
        Invalid comment link.
      </Alert>
    );
  }

  return (

    <Stack gap="lg">

      <Link
        to="/tasks"
        className={classes.backLink}
      >

        <IconChevronLeft size={16} />

        All tasks

      </Link>

      <div>

        <Title order={1}>
          Comment discussion
        </Title>

        <Text size="sm" c="dimmed" mt={6}>

          Comment #{numericCommentId}

        </Text>

      </div>

      <Paper
        withBorder
        radius={12}
        className={classes.panel}
      >

        {isPending && (

          <Center mih={200}>
            <Loader role="status" aria-label="Loading comment" />
          </Center>

        )}

        {isError && (

          <Stack>

            <Alert color="red" title="Unable to load comment">

              {error instanceof Error
                ? error.message
                : "This comment is unavailable."}

            </Alert>

            <Button
              variant="light"
              onClick={() => refetch()}
            >
              Retry
            </Button>

          </Stack>

        )}

        {thread && !isError && !hasTarget && (

          <Alert color="yellow">
            The requested comment could not be
            found in this thread.
          </Alert>

        )}

        {thread && currentUser && hasTarget && (

          <CommentThread

            key={numericCommentId}

            comments={comments}

            currentUserId={currentUser.id}

            activeReplyId={null}

            activeEditId={null}

            onCloseReply={noAction}

            onCloseEdit={noAction}

            focusCommentId={numericCommentId}

            readOnly

          />

        )}

      </Paper>

    </Stack>

  );
}