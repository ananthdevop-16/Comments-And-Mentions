import { useInfiniteQuery } from "@tanstack/react-query";

import { getComments } from "../api/commentsApi";

import { commentKeys } from "./useComments";

const PAGE_SIZE = 5;

export function useInfiniteComments(
  itemType: string,
  itemId: number
) {

  return useInfiniteQuery({

    queryKey: [
      ...commentKeys.item(itemType, itemId),
      "infinite",
      PAGE_SIZE,
    ],

    queryFn: async ({ pageParam, signal }) => {
      const result = await getComments(
        itemType,
        itemId,
        {
          page: pageParam,
          size: PAGE_SIZE,
        },
        signal
      );
      if (result.page !== pageParam) {
        throw new Error("Unexpected comment page. Please retry.");
      }
      return result;
    },
    retry: false,

    initialPageParam: 0,

    getNextPageParam: (lastPage) => {

      if (
        lastPage.last ||
        lastPage.page + 1 >= lastPage.totalPages
      ) {
        return undefined; //Returning undefined tells React Query that there are no more pages to fetch.    
      }

      return lastPage.page + 1;
    },

    enabled:
      itemType.trim().length > 0 &&
      Number.isSafeInteger(itemId) &&
      itemId > 0,

    staleTime: 30 * 1000,

  });
}
