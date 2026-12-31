import {
  useMutation,
  useQueryClient,
} from "@tanstack/react-query";

import { deleteComment } from "../api/commentsApi";

import { commentKeys } from "./useComments";

import { itemKeys } from "../../items/hooks/useItems";

export function useDeleteComment(
  itemType: string,
  itemId: number
) {

  const queryClient = useQueryClient();

  return useMutation({

    mutationFn: (commentId: number) =>
      deleteComment(commentId),

    retry: false,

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

        queryClient.invalidateQueries({
          queryKey: itemKeys.lists(),
        }),

        queryClient.invalidateQueries({
          queryKey: itemKeys.detail(itemType, itemId),
        }),

      ]);

    },

  });
}