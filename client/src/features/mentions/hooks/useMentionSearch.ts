import { useDebouncedValue } from "@mantine/hooks";

import { useEffect } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";

import { searchUsers } from "../api/mentionsApi";

export const mentionKeys = {

  all: ["mentions"] as const,

  resolve: (username: string) =>
    [...mentionKeys.all, "resolve", username.toLowerCase()] as const,

  resolveBatch: (usernames: string[]) =>
    [...mentionKeys.all, "resolve-batch", usernames] as const,
  
  search: (query: string) =>
    [...mentionKeys.all, "search", query] as const,

};

const DEBOUNCE_DELAY = 300;

const PAGE_SIZE = 10;

export function useMentionSearch(
  query: string | null
) {

  const queryClient = useQueryClient();
  const normalizedQuery = query?.trim().toLowerCase() ?? "";

  const [debouncedQuery] =
    useDebouncedValue(
      normalizedQuery,
      DEBOUNCE_DELAY
    );

  const isDebouncing =
    normalizedQuery !== debouncedQuery; //isDebouncing tells you whether the hook is still waiting for the latest search term.

  const canSearch =
    query !== null &&
    normalizedQuery.length > 0 &&
    !isDebouncing;

  const searchQuery = useQuery({

    queryKey: mentionKeys.search(debouncedQuery),

    queryFn: ({ signal }) =>
      searchUsers(
        {
          q: debouncedQuery,
          page: 0,
          size: PAGE_SIZE,
        },
        signal
      ),

    enabled: canSearch,

    staleTime: 60 * 1000,

    retry: false,

  });

  // An exact username returned by search is positive evidence. Missing
  // names may simply be on another page, so never seed negative results.
  const { data, dataUpdatedAt } = searchQuery;
  useEffect(() => {
    if (!data) return;
    for (const user of data.content) {
      const key = mentionKeys.resolve(user.username);
      const cached = queryClient.getQueryState(key);
      if (!cached || cached.dataUpdatedAt < dataUpdatedAt) {
        queryClient.setQueryData(key, true, { updatedAt: dataUpdatedAt });
      }
    }
  }, [data, dataUpdatedAt, queryClient]);

  return {

    users: canSearch
      ? searchQuery.data?.content ?? []
      : [],

    isDebouncing,

    isSearching:
      canSearch && searchQuery.isFetching,

    hasSearchError:
      canSearch && searchQuery.isError,

  };
}