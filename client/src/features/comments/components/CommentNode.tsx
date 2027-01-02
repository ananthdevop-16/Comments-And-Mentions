import { memo, useLayoutEffect, useMemo, useRef, useState } from "react";

import { Avatar, Text } from "@mantine/core";

import {
  IconChevronDown,
  IconChevronRight,
} from "@tabler/icons-react";

import dayjs from "dayjs";
import utc from "dayjs/plugin/utc";

import CommentComposer from "./CommentComposer";
import CommentEditor from "./CommentEditor";
import CommentBody from "./CommentBody";

import type { CommentResponse } from "../types";

import { getInitials } from "../../../utils/getInitials";

import classes from "./CommentNode.module.css";

dayjs.extend(utc);

const REPLY_BATCH = 20;
const MAX_INDENT = 5;

interface CommentNodeProps {
  comment: CommentResponse;
  currentUserId: number;
  depth?: number;

  itemType?: string;
  itemId?: number;

  active?: {
    path: ReadonlySet<number>;
    activeReplyId: number | null;
    activeEditId: number | null;
  };
  focusPath?: ReadonlySet<number>;

  knownUsernames: ReadonlySet<string>;

  focusCommentId?: number;
  readOnly?: boolean;

  onCloseReply: () => void;
  onCloseEdit: (commentId: number) => void;

  onReply?: (comment: CommentResponse) => void;
  onEdit?: (comment: CommentResponse) => void;
  onDelete?: (comment: CommentResponse) => void;
}

const CommentNode = memo(function CommentNodeView({
  comment,
  currentUserId,
  depth = 0,
  itemType,
  itemId,
  active,
  focusPath,
  onCloseReply,
  onCloseEdit,
  onReply,
  onEdit,
  onDelete,
  focusCommentId,
  readOnly = false,
  knownUsernames,
}: CommentNodeProps) {

  const ancestorOf =
    focusPath && comment.id !== focusCommentId
      ? focusCommentId
      : undefined;

  const [expanded, setExpanded] = useState(
    ancestorOf !== undefined ||
    (depth < 1 && comment.replies.length <= 5)
  );

  // Reopen the path when a new target arrives, respecting manual
  // collapses during subsequent updates to the same thread.
  useLayoutEffect(() => {
    if (ancestorOf !== undefined) {
      setExpanded(true);
    }
  }, [ancestorOf]);

  // Comment properties

  const isOwner =
    comment.author.id === currentUserId;

  const isDeleted = comment.deleted;
  // Persisted comments use UTC LocalDateTime, while optimistic comments already include Z.
  const createdAt = dayjs.utc(comment.createdAt).local();

  const isOptimistic =
    comment.optimistic !== undefined;

  const hasReplies =
    comment.replies.length > 0;

  const replyCount =
    comment.replies.length;

  const [limit, setLimit] = useState(REPLY_BATCH);
  const [posted, setPosted] = useState<ReadonlySet<number>>(() => new Set());
  const pendingReveal = useRef<number | null>(null);
  // Find exceptions once per data/path change, not on each "Show more" click.
  const extraIndices = useMemo(() => {
    const indices: number[] = [];
    if (expanded) {
      for (let i = REPLY_BATCH; i < comment.replies.length; i++) {
        const reply = comment.replies[i];
        if (reply.optimistic || posted.has(reply.id) ||
            focusPath?.has(reply.id) || active?.path.has(reply.id)) {
          indices.push(i);
        }
      }
    }
    return indices;
  }, [comment.replies, expanded, posted, focusPath, active?.path]);
  const visible = expanded ? comment.replies.slice(0, limit) : [];
  for (const i of extraIndices) {
    if (i >= limit) visible.push(comment.replies[i]);
  }
  const remaining = replyCount - visible.length;

  // Check whether the current comment is being edited

  const isEditing =

    !readOnly &&

    active?.activeEditId === comment.id &&

    isOwner &&

    !isDeleted &&

    !isOptimistic;

  const replying = active?.activeReplyId === comment.id;
  const editButton = useRef<HTMLButtonElement>(null);
  const replyButton = useRef<HTMLButtonElement>(null);
  const previousForm = useRef<"edit" | "reply" | null>(null);

  useLayoutEffect(() => {
    const previous = previousForm.current;
    previousForm.current = isEditing ? "edit" : replying ? "reply" : null;
    if (previous && !previousForm.current && document.activeElement === document.body) {
      const trigger = previous === "edit" ? editButton : replyButton;
      trigger.current?.focus();
    }
  }, [isEditing, replying]);

  useLayoutEffect(() => {
    if (pendingReveal.current === null || !expanded) return;
    const reply = document.getElementById(`comment-${pendingReveal.current}`);
    if (reply) {
      pendingReveal.current = null;
      reply.focus({ preventScroll: true });
      reply.scrollIntoView({ block: "nearest" });
    }
  }, [expanded, posted, comment.replies]);

  const label = `comment ${comment.id} by ${comment.author.displayName}`;

  // Check whether this is the linked comment

  const isFocused =
    focusCommentId === comment.id;

  const children = visible.map((reply) => (
    <CommentNode
      key={reply.id}
      comment={reply}
      currentUserId={currentUserId}
      depth={depth + 1}
      itemType={itemType}
      itemId={itemId}
      active={active?.path.has(reply.id) ? active : undefined}
      onCloseReply={onCloseReply}
      onCloseEdit={onCloseEdit}
      onReply={onReply}
      onEdit={onEdit}
      onDelete={onDelete}
      knownUsernames={knownUsernames}
      focusPath={focusPath?.has(reply.id) ? focusPath : undefined}
      focusCommentId={focusPath?.has(reply.id) ? focusCommentId : undefined}
      readOnly={readOnly}
    />
  ));

  if (expanded && remaining > 0) {
    children.splice(limit, 0,
      <button key="more" type="button" className={classes.more}
        aria-label={`Show more replies to ${label}, ${remaining} remaining`}
        onClick={() => setLimit(current => current + REPLY_BATCH)}>
        Show more replies ({remaining.toLocaleString()} remaining)
      </button>
    );
  }

  const indented = depth < MAX_INDENT;
  const row = (

    <article

      id={`comment-${comment.id}`}
      tabIndex={-1}
      aria-label={isFocused ? "Linked " + label : label}
      aria-current={isFocused ? "location" : undefined}

      className={`${classes.node} ${
        isOptimistic ? classes.optimistic : ""
      }`}

    >

      {/* Current comment */}

      <div

        className={`${classes.comment} ${
          isFocused ? classes.focusedComment : ""
        }`}

      >

        {/* Author avatar */}

        <Avatar
          aria-hidden="true"
          size={34}
          radius={8}
          className={classes.avatar}
        >

          {getInitials(comment.author.displayName)}

        </Avatar>

        <div className={classes.content}>

          {/* Author name */}

          <Text className={classes.authorName}>

            {comment.author.displayName}

            {isOwner && (
              <span className={classes.you}>
                {" "}(you)
              </span>
            )}

          </Text>

          {/* Timestamp and optimistic status */}

          <Text className={classes.timestamp}>

            <time dateTime={createdAt.toISOString()}>{createdAt.format(
              "MMM D, YYYY [at] h:mm A"
            )}</time>

            {comment.editedAt && !isDeleted && (
              <span> · edited</span>
            )}

            {comment.optimistic === "pending" && (
              <span className={classes.pendingStatus}>
                {" "}· Sending...
              </span>
            )}

            {comment.optimistic === "syncing" && (
              <span className={classes.pendingStatus}>
                {" "}· Synchronizing...
              </span>
            )}

          </Text>

          {/* Comment body or inline editor */}

          {isEditing &&
            itemType !== undefined &&
            itemId !== undefined ? (

              <CommentEditor

                comment={comment}

                itemType={itemType}

                itemId={itemId}

                onCancel={() =>
                  onCloseEdit(comment.id)
                }

                onSuccess={() =>
                  onCloseEdit(comment.id)
                }

              />

          ) : isDeleted ? (

            <div className={classes.deletedBody}>
              [deleted]
            </div>

          ) : (

            <CommentBody

              body={comment.body}

              knownUsernames={knownUsernames}

            />

          )}

          {/* Comment actions */}

          <div className={classes.actions}>

            {/* Reply */}

            {!readOnly &&
              !isDeleted &&
              !isEditing &&
              !isOptimistic && (

                <button

                  type="button"

                  className={classes.action}

                  ref={replyButton}
                  aria-expanded={replying}
                  aria-label={`Reply to ${label}`}
                  disabled={!onReply}

                  onClick={() => {

                    setExpanded(true);

                    onReply?.(comment);

                  }}

                >
                  Reply
                </button>

            )}

            {/* Owner-only actions */}

            {!readOnly &&
              isOwner &&
              !isDeleted &&
              !isEditing &&
              !isOptimistic && (

                <>

                  <button

                    type="button"

                    className={classes.action}

                    ref={editButton}
                    aria-label={`Edit ${label}`}
                    disabled={!onEdit}

                    onClick={() =>
                      onEdit?.(comment)
                    }

                  >
                    Edit
                  </button>

                  <button

                    type="button"

                    className={classes.action}

                    id={`delete-comment-${comment.id}`}
                    aria-label={`Delete ${label}`}
                    disabled={!onDelete}

                    onClick={() =>
                      onDelete?.(comment)
                    }

                  >
                    Delete
                  </button>

                </>

            )}

            {/* Expand or collapse replies */}

            {hasReplies && (

              <button

                type="button"

                className={classes.action}

                aria-expanded={expanded}
                aria-controls={expanded && indented ? `replies-${comment.id}` : undefined}
                aria-label={`${expanded ? "Hide" : "Show"} ${replyCount} ${replyCount === 1 ? "reply" : "replies"} to ${label}`}

                onClick={() => {
                  if (expanded) setLimit(REPLY_BATCH);
                  setExpanded(!expanded);
                }}

              >

                {expanded ? (
                  <IconChevronDown size={14} />
                ) : (
                  <IconChevronRight size={14} />
                )}

                {expanded ? "Hide" : "Show"}{" "}

                {replyCount}{" "}

                {replyCount === 1
                  ? "reply"
                  : "replies"}

              </button>

            )}

          </div>

          {/* Nested reply composer */}

          {!readOnly &&
            !isDeleted &&
            !isEditing &&
            !isOptimistic &&
            itemType !== undefined &&
            itemId !== undefined &&
            replying && (

              <div className={classes.replyComposer}>

                <CommentComposer

                  itemType={itemType}

                  itemId={itemId}

                  parentId={comment.id}

                  onCancel={onCloseReply}

                  onSuccess={(id) => {

                    pendingReveal.current = id;
                    setPosted(previous => new Set(previous).add(id));
                    setExpanded(true);

                    onCloseReply();

                  }}

                />

              </div>

          )}

        </div>

      </div>

      {indented && children.length > 0 && (
        <div id={`replies-${comment.id}`} className={classes.replies}>
          {children}
        </div>
      )}

    </article>

  );

  // Beyond the visual indent cap, avoid a browser layout stack as deep as the thread.
  return indented ? row : <>{row}{children}</>;

});

export default CommentNode;
