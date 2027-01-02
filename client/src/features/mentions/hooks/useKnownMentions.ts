import { useMemo } from "react";
import {
  useQueries,
  useQueryClient,
} from "@tanstack/react-query";

import type { CommentResponse } from "../../comments/types";
import { collectMentionUsernames } from "../../comments/utils/commentTree";
import { resolveUsernames } from "../api/mentionsApi";
import { mentionKeys } from "./useMentionSearch";

const BATCH_SIZE = 100;
const STALE_TIME = 5 * 60 * 1000;

export function useKnownMentions(
  comments: CommentResponse[]
): ReadonlySet<string> {

  const queryClient = useQueryClient();

  const usernames = useMemo(
    () => collectMentionUsernames(comments).sort(),
    [comments]
  );

  const batches = useMemo(() => {

    const result: string[][] = [];

    for (let i = 0; i < usernames.length; i += BATCH_SIZE) {

      result.push(
        usernames.slice(i, i + BATCH_SIZE)
      );

    }

    return result;

  }, [usernames]);

  const resolved = useQueries({

    queries: batches.map((batch) => ({

      queryKey: mentionKeys.resolveBatch(batch),

      queryFn: async ({ signal }) => {

        const known: string[] = [];
        const unresolved: string[] = [];

        for (const username of batch) {

          const key = mentionKeys.resolve(username);

          const cached =
            queryClient.getQueryState<boolean>(key);

          if (
            cached &&
            typeof cached.data === "boolean" &&
            !cached.isInvalidated &&
            Date.now() - cached.dataUpdatedAt < STALE_TIME
          ) {

            if (cached.data) {
              known.push(username);
            }

          } else {

            unresolved.push(username);

          }

        }

        if (unresolved.length > 0) {

          const matches = new Set(
            await resolveUsernames(unresolved, signal)
          );

          if (signal.aborted) {
            throw new DOMException("Request aborted", "AbortError");
          }

          for (const username of unresolved) {

            const exists = matches.has(username);

            queryClient.setQueryData(
              mentionKeys.resolve(username),
              exists
            );

            if (exists) {
              known.push(username);
            }

          }

        }

        return known;

      },

      staleTime: STALE_TIME,

      retry: false,

    })),

    combine: (results) =>
      results.flatMap((result) => result.data ?? []),

  });

  return useMemo(
    () => new Set(resolved),
    [resolved]
  );
}
// import { useMemo } from "react";
// import { useQueries } from "@tanstack/react-query";
// import type { CommentResponse } from "../../comments/types";
// import { collectMentionUsernames } from "../../comments/utils/commentTree";
// import { isKnownUsername } from "../api/mentionsApi";
// import { mentionKeys } from "./useMentionSearch";

// export function useKnownMentions(comments: CommentResponse[]): ReadonlySet<string> {
//   const usernames = useMemo(() => collectMentionUsernames(comments), [comments]);

//   // React Query structurally shares the combined array when the matches
//   // are unchanged, keeping the Set passed to memoized comments stable.
//   const resolved = useQueries({
//     queries: usernames.map((username) => ({
//       queryKey: mentionKeys.resolve(username),
//       queryFn: ({ signal }: { signal: AbortSignal }) => isKnownUsername(username, signal),
//       staleTime: 5 * 60 * 1000,
//       retry: false,
//     })),
//     combine: (results) => usernames.filter(
//       (_, index) => results[index].isSuccess && results[index].data === true
//     ),
//   });

//   return useMemo(() => new Set(resolved), [resolved]);
// }
