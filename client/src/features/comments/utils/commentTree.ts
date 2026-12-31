import type { CommentResponse } from "../types";
import { extractMentionTokens } from "../../mentions/utils/mentionUtils";
export function findCommentById(
  comment: CommentResponse,
  commentId: number
): CommentResponse | undefined {

  if (comment.id === commentId) {
    return comment;
  }

  for (const reply of comment.replies) {

    const result = findCommentById(
      reply,
      commentId
    );

    if (result) {
      return result;
    }

  }

  return undefined;
} 

export function collectMentionUsernames(
  comments: CommentResponse[]
): string[] {

  const usernames = new Set<string>();

  const stack = [...comments];

  while (stack.length > 0) {

    const comment = stack.pop()!;

    if (!comment.deleted) {

      const tokens = extractMentionTokens(
        comment.body
      );

      for (const token of tokens) {

        usernames.add(
          token.username.toLowerCase()
        );

      }
    }

    for (const reply of comment.replies) {

      stack.push(reply);

    }
  }

  return Array.from(usernames);

}

export function appendReply(
  comments: CommentResponse[],
  parentId: number,
  reply: CommentResponse
): CommentResponse[] {

  for (const [index, comment] of comments.entries()) {
    const replies = comment.id === parentId
      ? [...comment.replies, reply]
      : appendReply(comment.replies, parentId, reply);

    if (replies !== comment.replies) {
      const updated = comments.slice();
      updated[index] = { ...comment, replies };
      return updated;
    }
  }
  return comments;
}

// Resolve a target once per thread instead of searching every visible subtree.
export function commentPath(comments: CommentResponse[], target?: number | null) {
  if (target == null) return undefined;
  const path = new Set<number>();
  function visit(comment: CommentResponse): boolean {
    if (comment.id !== target && !comment.replies.some(visit)) return false;
    path.add(comment.id);
    return true;
  }
  return comments.some(visit) ? path : undefined;
}

export function containsComment(
  comments: CommentResponse[],
  commentId: number
): boolean {

  return comments.some(

    (comment) =>

      comment.id === commentId ||

      containsComment(
        comment.replies,
        commentId
      )

  );

}