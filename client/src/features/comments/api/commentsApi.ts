import { apiFetch } from "../../../api/client";

import type { PageResponse } from "../../../api/types";
import type { UpdateCommentRequest } from "../types";
import type {
  CommentResponse,
  CommentFilters,
} from "../types";

import type {
  CreateCommentRequest,
  CreateCommentResponse,
} from "../types";

export function getComments(
  itemType: string,
  itemId: number,
  filters: CommentFilters,
  signal?: AbortSignal
): Promise<PageResponse<CommentResponse>> {

  const params = new URLSearchParams();

  params.set("page", String(filters.page));
  params.set("size", String(filters.size));

  return apiFetch<PageResponse<CommentResponse>>(
    `/items/${encodeURIComponent(itemType.toLowerCase())}/${itemId}/comments?${params.toString()}`,
    { signal }
  );
}

export function getCommentThread(
  commentId: number,
  signal?: AbortSignal
): Promise<CommentResponse> {

  return apiFetch<CommentResponse>(
    `/comments/${commentId}`,
    { signal }
  );
}

export function createComment(
  itemType: string,
  itemId: number,
  request: CreateCommentRequest,
  idempotencyKey: string
): Promise<CreateCommentResponse> {

  return apiFetch<CreateCommentResponse>(
    `/items/${itemType}/${itemId}/comments`,
    {
      method: "POST",
      headers: {
        "Idempotency-Key": idempotencyKey,
      },
      body: JSON.stringify(request),
    }
  );
}
export function updateComment(
  commentId: number,
  request: UpdateCommentRequest
): Promise<CommentResponse> {

  return apiFetch<CommentResponse>(
    `/comments/${commentId}`,
    {
      method: "PUT",
      body: JSON.stringify(request),
    }
  );
}

export function deleteComment(
  commentId: number
): Promise<void> {

  return apiFetch<void>(
    `/comments/${commentId}`,
    {
      method: "DELETE",
    }
  );
}

export function getRootThread(
  commentId: number,
  itemType: string,
  itemId: number,
  signal?: AbortSignal
): Promise<CommentResponse> {

  const params = new URLSearchParams();

  params.set("itemType", itemType);
  params.set("itemId", String(itemId));

  return apiFetch<CommentResponse>(
    `/comments/${commentId}/root-thread?${params.toString()}`,
    { signal }
  );
}