export interface AuthorResponse {
  id: number;
  displayName: string;
}

export interface CommentResponse {
  id: number;
  parentId: number | null;
  author: AuthorResponse;
  body: string;
  createdAt: string;
  editedAt: string | null;
  deleted: boolean;
  version: number;
  replies: CommentResponse[];
  optimistic?: "pending" | "syncing";
}

export interface CommentFilters {
  page: number;
  size: number;
}

export interface CreateCommentRequest {
  body: string;
  parentId?: number | null;
}

export interface UpdateCommentRequest {
  body: string;
  version: number;
}

export interface CreateCommentResponse {
  id: number;
  parentId: number | null;
  mentions: unknown[];
}

export interface CreateCommentVariables {
  tempId: number;
  idempotencyKey: string;
  createdAt: string;
  request: CreateCommentRequest;
}