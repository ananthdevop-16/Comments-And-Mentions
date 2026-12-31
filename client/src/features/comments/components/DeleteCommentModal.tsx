import {
  Alert,
  Button,
  Group,
  Modal,
  Text,
  ThemeIcon,
} from "@mantine/core";

import {
  IconAlertCircle,
  IconTrash,
} from "@tabler/icons-react";

import { notifications } from "@mantine/notifications";

import { ApiError } from "../../../api/errors";

import { useDeleteComment } from "../hooks/useDeleteComment";

import type { CommentResponse } from "../types";

import classes from "./DeleteCommentModal.module.css";

interface DeleteCommentModalProps {
  comment: CommentResponse;
  itemType: string;
  itemId: number;

  onClose: () => void;
}

export default function DeleteCommentModal({
  comment,
  itemType,
  itemId,
  onClose,
}: DeleteCommentModalProps) {

  const deleteMutation = useDeleteComment(
    itemType,
    itemId
  );

  function handleDelete() {

    if (deleteMutation.isPending) {
      return;
    }

    deleteMutation.mutate(comment.id, {

      onSuccess: () => {

        notifications.show({
          message: "Comment deleted.",
          role: "status",
          closeButtonProps: { "aria-label": "Dismiss notification" },
          color: "green",
        });

        onClose();

      },

    });
  }

  function handleClose() {

    if (!deleteMutation.isPending) {
      onClose();
    }

  }

  return (

    <Modal
      opened
      onClose={handleClose}
      title="Delete comment?"
      closeButtonProps={{ "aria-label": "Cancel deletion" }}
      centered
      size="sm"
      xOffset="sm"
      yOffset="sm"
      radius={12}
      closeOnClickOutside={!deleteMutation.isPending}
      closeOnEscape={!deleteMutation.isPending}
      withCloseButton={!deleteMutation.isPending}
      classNames={{
        title: classes.title,
        body: classes.body,
      }}
    >

      <ThemeIcon
        size={48}
        radius="xl"
        color="red"
        variant="light"
      >
        <IconTrash size={24} />
      </ThemeIcon>

      <Text
        size="sm"
        className={classes.description}
      >
        Are you sure you want to delete this comment?
        Its replies will remain visible.
      </Text>

      <div className={classes.preview}>

        <Text
          size="xs"
          fw={600}
          c="dimmed"
          mb={4}
        >
          COMMENT
        </Text>

        <Text
          size="sm"
          lineClamp={3}
        >
          {comment.body}
        </Text>

      </div>

      {deleteMutation.isError && (

        <Alert
          color="red"
          icon={<IconAlertCircle size={16} />}
          mt="md"
        >

          {deleteMutation.error instanceof ApiError
            ? deleteMutation.error.message
            : "Unable to delete this comment."}

        </Alert>

      )}

      <Group
        justify="flex-end"
        mt="xl"
        gap="sm"
      >

        <Button
          data-autofocus
          variant="default"
          radius={8}
          onClick={handleClose}
          disabled={deleteMutation.isPending}
        >
          Cancel
        </Button>

        <Button
          color="var(--app-danger)"
          radius={8}
          loading={deleteMutation.isPending}
          onClick={handleDelete}
        >
          Delete
        </Button>

      </Group>

    </Modal>

  );
}