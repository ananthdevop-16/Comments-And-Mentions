import { useState } from "react";

import type { FormEvent } from "react";

import {
  Alert,
  Button,
  Group,
  Text,
} from "@mantine/core";

import { IconAlertCircle } from "@tabler/icons-react";

import type { CommentResponse } from "../types";

import { ApiError } from "../../../api/errors";

import { useUpdateComment } from "../hooks/useUpdateComment";

import { getCommentThread } from "../api/commentsApi";

import { findCommentById } from "../utils/commentTree";
import MentionTextarea from "../../mentions/components/MentionTextarea";

import classes from "./CommentEditor.module.css";

interface CommentEditorProps {
  comment: CommentResponse;
  itemType: string;
  itemId: number;

  onCancel: () => void;
  onSuccess: () => void;
}

const MAX_BODY_LENGTH = 5000;

export default function CommentEditor({
  comment,
  itemType,
  itemId,
  onCancel,
  onSuccess,
}: CommentEditorProps) {

  const [body, setBody] = useState(comment.body);

  const [originalBody, setOriginalBody] =
    useState(comment.body);

  const [version, setVersion] =
    useState(comment.version);

  const [reloading, setReloading] =
    useState(false);

  const [reloadError, setReloadError] =
    useState<string | null>(null);

  const updateMutation = useUpdateComment(
    itemType,
    itemId
  );

  const isConflict =
    updateMutation.error instanceof ApiError &&
    updateMutation.error.status === 409;

  const isValid =
    body.trim().length > 0 &&
    body.length <= MAX_BODY_LENGTH &&
    body.trim() !== originalBody.trim();

  const isBusy =
    updateMutation.isPending || reloading;

  function handleSubmit(
    event: FormEvent<HTMLFormElement>
  ) {

    event.preventDefault();

    if (!isValid || isBusy || isConflict) {
      return;
    }

    updateMutation.mutate(

      {
        commentId: comment.id,

        request: {
          body: body.trim(),
          version,
        },
      },

      {
        onSuccess: () => {
          onSuccess();
        },
      }

    );
  }

  const bodyError = updateMutation.error instanceof ApiError
    ? updateMutation.error.errors.find(({ field }) => field === "body")?.message
    : undefined;

  async function reloadLatestComment() {

    setReloading(true);
    setReloadError(null);

    try {

      const thread = await getCommentThread(
        comment.id
      );

      const latestComment = findCommentById(
        thread,
        comment.id
      );

      if (!latestComment || latestComment.deleted) {

        setReloadError(
          "This comment no longer exists or has been deleted."
        );

        return;
      }

      setBody(latestComment.body);

      setOriginalBody(latestComment.body);

      setVersion(latestComment.version);

      updateMutation.reset();

    } catch {

      setReloadError(
        "Unable to reload the comment. Please try again."
      );

    } finally {

      setReloading(false);

    }
  }

  return (
    

    <form
      className={classes.editor}
      onSubmit={handleSubmit}
    >

      <MentionTextarea

        value={body}

        onChange={(newBody) => {

          setBody(newBody);

          if (
            updateMutation.isError &&
            !isConflict
          ) {
            updateMutation.reset();
          }

        }}

        ariaLabel="Edit comment"
        autoFocus
        validationError={bodyError}

        disabled={isBusy}

        maxLength={MAX_BODY_LENGTH}

        inputClassName={classes.input}

      />

      {/* Version conflict */}

      {isConflict && (

        <Alert
          color="yellow"
          title="Comment has changed"
          icon={<IconAlertCircle size={18} />}
          className={classes.alert}
        >

          Someone updated this comment after
          you opened the editor.

          Reload the latest version before saving.
          Reloading will discard your current draft.

          <Button
            type="button"
            color="brand"
            variant="light"
            size="xs"
            mt="sm"
            loading={reloading}
            onClick={reloadLatestComment}
          >
            Reload latest version
          </Button>

        </Alert>

      )}

      {/* Other errors */}

      {updateMutation.isError && !isConflict && !bodyError && (

        <Alert
          color="red"
          icon={<IconAlertCircle size={16} />}
          className={classes.alert}
        >

          {updateMutation.error instanceof ApiError
            ? updateMutation.error.message
            : "Unable to update the comment."}

        </Alert>

      )}

      {reloadError && (

        <Alert
          color="red"
          className={classes.alert}
        >
          {reloadError}
        </Alert>

      )}

      <div className={classes.footer}>

        <Text size="xs" c="dimmed">
          {body.length}/{MAX_BODY_LENGTH}
        </Text>

        <Group gap="sm">

          <Button
            type="button"
            variant="default"
            radius={8}
            disabled={isBusy}
            onClick={onCancel}
          >
            Cancel
          </Button>

          <Button
            type="submit"
            radius={8}
            disabled={
              !isValid ||
              isBusy ||
              isConflict
            }
            loading={updateMutation.isPending}
          >
            Save changes
          </Button>

        </Group>

      </div>

    </form>
            
  );
  
}