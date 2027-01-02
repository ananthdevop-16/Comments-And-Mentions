import { useEffect, useMemo } from "react";
import type { CommentResponse } from "../types";

import { commentPath } from "../utils/commentTree";
import CommentNode from "./CommentNode";

import { useKnownMentions } from "../../mentions/hooks/useKnownMentions";

import classes from "./CommentThread.module.css";

interface CommentThreadProps {
  comments: CommentResponse[];
  currentUserId: number;

  itemType?: string;
  itemId?: number;

  activeReplyId: number | null;
  activeEditId: number | null;

  focusCommentId?: number;
  readOnly?: boolean;

  onCloseReply: () => void;
  onCloseEdit: (commentId: number) => void;

  onReply?: (comment: CommentResponse) => void;
  onEdit?: (comment: CommentResponse) => void;
  onDelete?: (comment: CommentResponse) => void;
}

export default function CommentThread({
  comments,
  currentUserId,
  itemType,
  itemId,
  activeReplyId,
  activeEditId,
  focusCommentId,
  readOnly = false,
  onCloseReply,
  onCloseEdit,
  onReply,
  onEdit,
  onDelete,
}: CommentThreadProps) {

  const knownUsernames = useKnownMentions(comments);
  const focusPath = useMemo(
    () => commentPath(comments, focusCommentId),
    [comments, focusCommentId]
  );
  // Edit and reply are mutually exclusive. Only their ancestor branch
  // receives a new prop when the open form changes.
  const active = useMemo(() => {
    const path = commentPath(comments, activeEditId ?? activeReplyId);
    return path ? { path, activeEditId, activeReplyId } : undefined;
  }, [comments, activeEditId, activeReplyId]);

  useEffect(() => {
    if (focusCommentId === undefined) return;

    // Wait for the ancestors to expand and center only the comment row.
    const frame = requestAnimationFrame(() => {
      const row = document.getElementById(`comment-${focusCommentId}`)?.firstElementChild;
      if (!row) return;
      if (document.activeElement === document.body) {
        row.parentElement?.focus({ preventScroll: true });
      }
      const viewport = window.visualViewport?.height ?? window.innerHeight;
      row.scrollIntoView({
        behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth",
        block: row.clientHeight > viewport * 0.65 ? "start" : "center",
      });
    });

    return () => cancelAnimationFrame(frame);
  }, [focusCommentId]);

  return (
    <section
      className={classes.thread}
      aria-label="Comment threads"
    >
      {comments.map((comment) => (
        <CommentNode
          key={comment.id}
          comment={comment}
          currentUserId={currentUserId}
          depth={0}
          itemType={itemType}
          itemId={itemId}
          active={active?.path.has(comment.id) ? active : undefined}
          knownUsernames={knownUsernames}
          focusPath={focusPath?.has(comment.id) ? focusPath : undefined}
          focusCommentId={focusPath?.has(comment.id) ? focusCommentId : undefined}
          readOnly={readOnly}
          onCloseReply={onCloseReply}
          onCloseEdit={onCloseEdit}
          onReply={onReply}
          onEdit={onEdit}
          onDelete={onDelete}
        />
      ))}
    </section>
  );
}
