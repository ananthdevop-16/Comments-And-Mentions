import {
  keepPreviousData,
  useQuery,
} from "@tanstack/react-query";

import { getItems } from "../api/itemsApi";

import type { ItemFilters } from "../types";

export const itemKeys = {

  all: ["items"] as const,

  lists: () => [...itemKeys.all, "list"] as const,

  list: (filters: ItemFilters) =>
    [
      ...itemKeys.lists(),
      filters,
    ] as const,

  detail: (
    itemType: string,
    itemId: number
  ) => [

    ...itemKeys.all,

    "detail",

    itemType.toLowerCase(),

    itemId,

  ] as const,

};

export function useItems(filters: ItemFilters) {

  return useQuery({

    queryKey: itemKeys.list(filters),

    queryFn: ({ signal }) =>
      getItems(filters, signal), //React Query executes this function when it needs to fetch data.

    placeholderData: keepPreviousData,

    staleTime: 30 * 1000,

  });
}