import {
  useMutation,
  useQueryClient,
} from "@tanstack/react-query";

import { updateComment } from "../api/commentsApi";

import { commentKeys } from "./useComments";

import type { UpdateCommentRequest } from "../types";

interface UpdateCommentVariables {
  commentId: number;
  request: UpdateCommentRequest;
}

export function useUpdateComment(
  itemType: string,
  itemId: number
) {

  const queryClient = useQueryClient();

  return useMutation({

    mutationFn: ({
      commentId,
      request,
    }: UpdateCommentVariables) =>

      updateComment(commentId, request),

    onSuccess: async () => {

      await Promise.all([

        queryClient.invalidateQueries({
          queryKey: commentKeys.item(
            itemType,
            itemId
          ),
        }),

        queryClient.invalidateQueries({
          queryKey: commentKeys.threads(),
        }),

      ]);

    },

  });
}