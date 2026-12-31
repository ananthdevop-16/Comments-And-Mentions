import { useMemo } from "react";
import { useQueries } from "@tanstack/react-query";
import type { CommentResponse } from "../../comments/types";
import { collectMentionUsernames } from "../../comments/utils/commentTree";
import { isKnownUsername } from "../api/mentionsApi";
import { mentionKeys } from "./useMentionSearch";

export function useKnownMentions(comments: CommentResponse[]): ReadonlySet<string> {
  const usernames = useMemo(() => collectMentionUsernames(comments), [comments]);

  // React Query structurally shares the combined array when the matches
  // are unchanged, keeping the Set passed to memoized comments stable.
  const resolved = useQueries({
    queries: usernames.map((username) => ({
      queryKey: mentionKeys.resolve(username),
      queryFn: ({ signal }: { signal: AbortSignal }) => isKnownUsername(username, signal),
      staleTime: 5 * 60 * 1000,
      retry: false,
    })),
    combine: (results) => usernames.filter(
      (_, index) => results[index].isSuccess && results[index].data === true
    ),
  });

  return useMemo(() => new Set(resolved), [resolved]);
}
