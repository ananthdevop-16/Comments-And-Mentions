import { useQuery, skipToken } from "@tanstack/react-query";

import { getRootThread } from "../api/commentsApi";

import { commentKeys } from "./useComments";

export function useRootThread(
  itemType: string,
  itemId: number,
  commentId: number | undefined,
  alreadyFound: boolean
) {

  const canFetch =
    commentId !== undefined &&
    !alreadyFound &&
    itemType.trim().length > 0 &&
    Number.isSafeInteger(itemId) &&
    itemId > 0;

  return useQuery({

    queryKey: commentKeys.rootThread(
      itemType,
      itemId,
      commentId
    ),

    queryFn: canFetch
      ? ({ signal }) =>
          getRootThread(
            commentId,
            itemType,
            itemId,
            signal
          )
      : skipToken,

    staleTime: 30 * 1000,

    retry: false,

  });
}