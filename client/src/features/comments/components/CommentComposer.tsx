import { useRef, useState, type FormEvent } from "react";

import {
  Alert,
  Button,
  Group,
  Text
} from "@mantine/core";
import { generateTemporaryId } from "../utils/temporaryId";
import { IconAlertCircle } from "@tabler/icons-react";

import { ApiError } from "../../../api/errors";

import { useCreateComment } from "../hooks/useCreateComment";
import MentionTextarea from "../../mentions/components/MentionTextarea";

import classes from "./CommentComposer.module.css";

import type { CreateCommentVariables } from "../types";

interface CommentComposerProps {
  itemType: string;
  itemId: number;

  parentId?: number | null;

  onSuccess?: (commentId: number) => void;
  onCancel?: () => void;
}

const MAX_BODY_LENGTH = 5000;

export default function CommentComposer({
  itemType,
  itemId,
  parentId = null,
  onSuccess,
  onCancel,
}: CommentComposerProps) {

  const [body, setBody] = useState("");

  const submission = useRef<{
    itemType: string;
    itemId: number;
    variables: CreateCommentVariables;
  } | null>(null);

  const submitting = useRef(false);

  const createMutation = useCreateComment(
    itemType,
    itemId
  );

  const isReply = parentId !== null;

  const isValid =
    body.trim().length > 0 &&
    body.length <= MAX_BODY_LENGTH;

  const bodyError = createMutation.error instanceof ApiError
    ? createMutation.error.errors.find(({ field }) => field === "body")?.message
    : undefined;

  // function handleSubmit(event: FormEvent<HTMLFormElement>) {
  //   event.preventDefault();
  //   if (!isValid || createMutation.isPending) return;

  //   createMutation.mutate(
  //     {
  //       tempId: generateTemporaryId(),
  //       createdAt: new Date().toISOString(),
  //       request: { body: body.trim(), parentId },
  //     },
  //     {
  //       onSuccess: () => {
  //         setBody("");
  //         onSuccess?.();
  //       },
  //     }
  //   );
  // }
  function handleSubmit(event: FormEvent<HTMLFormElement>) {

    event.preventDefault();

    if (
      !isValid ||
      createMutation.isPending ||
      submitting.current
    ) {
      return;
    }

    const request = {
      body: body.trim(),
      parentId,
    };

    const previous = submission.current;

    const isSameSubmission =
      previous !== null &&
      previous.itemType === itemType &&
      previous.itemId === itemId &&
      previous.variables.request.body === request.body &&
      previous.variables.request.parentId === request.parentId;

    const variables: CreateCommentVariables =
      isSameSubmission
        ? previous.variables
        : {
            tempId: generateTemporaryId(),
            createdAt: new Date().toISOString(),
            idempotencyKey: crypto.randomUUID(),
            request,
          };

    submission.current = {
      itemType,
      itemId,
      variables,
    };

    submitting.current = true;

    createMutation.mutate(variables, {

      onSuccess: ({ id }) => {

        submission.current = null;

        setBody("");

        onSuccess?.(id);
      },

      onSettled: () => {
        submitting.current = false;
      },

    });
  }

  return (

    <form
      className={classes.composer}
      onSubmit={handleSubmit}
    >

      <MentionTextarea

        value={body}

        onChange={(newBody) => {

          setBody(newBody);

          if (createMutation.isError) {
            createMutation.reset();
          }

        }}

        placeholder={
          isReply
            ? "Write a reply..."
            : "Write a comment..."
        }

        ariaLabel={
          isReply
            ? "Write a reply"
            : "Write a comment"
        }

        autoFocus={isReply}
        validationError={bodyError}
        disabled={createMutation.isPending}

        maxLength={MAX_BODY_LENGTH}

        inputClassName={classes.input}

      />

      {createMutation.isError && !bodyError && (

        <Alert
          color="red"
          icon={<IconAlertCircle size={16} />}
          className={classes.error}
        >

          {createMutation.error instanceof ApiError
            ? createMutation.error.message
            : "Unable to post your comment. Please try again."}

        </Alert>

      )}

      <div className={classes.footer}>

        <Group gap="sm">

          <Text size="xs" c="dimmed">
            @ Mention teammate
          </Text>

          <Text size="xs" c="dimmed">
            {body.length}/{MAX_BODY_LENGTH}
          </Text>

        </Group>

        <Group gap="sm">

          {isReply && (

            <Button
              type="button"
              variant="default"
              radius={8}
              disabled={createMutation.isPending}
              onClick={onCancel}
            >
              Cancel
            </Button>

          )}

          <Button
            type="submit"
            radius={8}
            disabled={!isValid}
            loading={createMutation.isPending}
          >
            {createMutation.isError
              ? "Retry"
              : isReply
                ? "Post reply"
                : "Post comment"}
          </Button>

        </Group>

      </div>

    </form>

  );
}
