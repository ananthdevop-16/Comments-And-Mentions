import {
  useQuery,
  keepPreviousData,
} from "@tanstack/react-query";

import { getComments } from "../api/commentsApi";

import type { CommentFilters } from "../types";

export const commentKeys = {

  all: ["comments"] as const,

  lists: () =>
    [...commentKeys.all, "list"] as const,

  item: (
    itemType: string,
    itemId: number
  ) =>
    [
      ...commentKeys.lists(),
      itemType.toLowerCase(),
      itemId,
    ] as const,

  list: (
    itemType: string,
    itemId: number,
    filters: CommentFilters
  ) =>
    [
      ...commentKeys.item(itemType, itemId),
      filters,
    ] as const,

  threads: () =>
    [...commentKeys.all, "thread"] as const,

  thread: (commentId: number) =>
    [...commentKeys.threads(), commentId] as const,

  rootThread: (
    itemType: string,
    itemId: number,
    commentId: number | undefined
  ) =>
    [
      ...commentKeys.threads(),
      "root",
      itemType.toLowerCase(),
      itemId,
      commentId,
    ] as const,

};

export function useComments(
  itemType: string,
  itemId: number,
  filters: CommentFilters
) {

  return useQuery({

    queryKey: commentKeys.list(
      itemType,
      itemId,
      filters
    ),

    queryFn: ({ signal }) =>
      getComments(
        itemType,
        itemId,
        filters,
        signal
      ),

    enabled:
      itemType.trim().length > 0 &&
      Number.isSafeInteger(itemId) &&
      itemId > 0,

      placeholderData: keepPreviousData,
    // placeholderData: (previousData, previousQuery) => {

    //   const previousKey = previousQuery?.queryKey;

    //   if (
    //     previousKey?.[2] === itemType.toLowerCase() &&
    //     previousKey?.[3] === itemId
    //   ) {
    //     return keepPreviousData(previousData);
    //   }

    //   return undefined;
    // },

    staleTime: 30 * 1000,

  });
}