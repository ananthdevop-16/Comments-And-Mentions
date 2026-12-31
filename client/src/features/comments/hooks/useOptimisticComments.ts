import { useMemo } from "react";
import { useMutationState } from "@tanstack/react-query";

import type {
  CommentResponse,
  CreateCommentResponse,
  CreateCommentVariables,
  AuthorResponse,
} from "../types";

import { createCommentKey } from "./useCreateComment";

import { appendReply } from "../utils/commentTree";

export function useOptimisticComments(

  itemType: string,
  itemId: number,

  serverComments: CommentResponse[],

  author: AuthorResponse | undefined

): CommentResponse[] {

  const mutations = useMutationState({

    filters: {

      mutationKey: createCommentKey(
        itemType,
        itemId
      ),

      exact: true,

    },

    select: (mutation) => ({

      status: mutation.state.status,

      variables:
        mutation.state.variables as
          CreateCommentVariables | undefined,

      response:
        mutation.state.data as
          CreateCommentResponse | undefined,

      submittedAt:
        mutation.state.submittedAt,

    }),

  });

  return useMemo(() => {
    if (!author || !mutations.length) return serverComments;

    // Check all completed mutations against one snapshot of the loaded IDs.
    const loaded = new Set<number>();
    if (mutations.some(({ response }) => response)) {
      const stack = [...serverComments];
      while (stack.length) {
        const comment = stack.pop()!;
        loaded.add(comment.id);
        stack.push(...comment.replies);
      }
    }

    let result = serverComments;

    const relevantMutations = mutations

      .filter((mutation) =>

        mutation.status === "pending" ||
        mutation.status === "success"

      )

      .sort(

        (first, second) =>
          first.submittedAt - second.submittedAt

      );

    for (const mutation of relevantMutations) {

      const variables = mutation.variables;

      if (!variables) {
        continue;
      }

      const serverId = mutation.response?.id;

      if (
        serverId !== undefined &&
        loaded.has(serverId)
      ) {
        continue;
      }

      const optimisticComment: CommentResponse = {

        id: serverId ?? variables.tempId,

        parentId:
          variables.request.parentId ?? null,

        author: { id: author.id, displayName: author.displayName },

        body: variables.request.body,

        createdAt: variables.createdAt,

        editedAt: null,

        deleted: false,

        version: 0,

        replies: [],

        optimistic:

          mutation.status === "pending"
            ? "pending"
            : "syncing",

      };

      if (optimisticComment.parentId === null) {

        result = [
          optimisticComment,
          ...result,
        ];

      } else {

        result = appendReply(

          result,

          optimisticComment.parentId,

          optimisticComment

        );

      }

    }

    return result;

  }, [author, mutations, serverComments]);
}
