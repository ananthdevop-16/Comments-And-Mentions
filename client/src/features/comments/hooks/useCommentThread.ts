import { useQuery } from "@tanstack/react-query";

import { getCommentThread } from "../api/commentsApi";

import { commentKeys } from "./useComments";

export function useCommentThread(
  commentId: number
) {

  return useQuery({

    queryKey: commentKeys.thread(commentId),

    queryFn: ({ signal }) =>
      getCommentThread(commentId, signal),
    
    enabled:
      Number.isSafeInteger(commentId) &&
      commentId > 0,

    staleTime: 30 * 1000,

  });
}