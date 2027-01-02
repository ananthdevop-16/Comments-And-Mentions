import {
  useMutation,
  useQueryClient,
} from "@tanstack/react-query";

import { createComment } from "../api/commentsApi";

import { commentKeys } from "./useComments";

import { itemKeys } from "../../items/hooks/useItems";

import type { CreateCommentVariables } from "../types";

export const createCommentKey = (
  itemType: string,
  itemId: number
) => [

  "comments",
  "create",
  itemType.toLowerCase(),
  itemId,

] as const;

export function useCreateComment(
  itemType: string,
  itemId: number
) {

  const queryClient = useQueryClient();

  return useMutation({

    mutationKey: createCommentKey(
      itemType,
      itemId
    ),

    mutationFn: ({
      request,
      idempotencyKey,
    }: CreateCommentVariables) =>

      createComment(
        itemType,
        itemId,
        request,
        idempotencyKey
      ),

    retry: false,

    onSuccess: () => {

      void queryClient.invalidateQueries({
        queryKey: commentKeys.item(
          itemType,
          itemId
        ),
      });

      void queryClient.invalidateQueries({
        queryKey: commentKeys.threads(),
      });

      void queryClient.invalidateQueries({
        queryKey: itemKeys.lists(),
      });

      void queryClient.invalidateQueries({
        queryKey: itemKeys.detail(itemType, itemId),
      });

    },

  });
}