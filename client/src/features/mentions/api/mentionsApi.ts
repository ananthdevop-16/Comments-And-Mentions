import { apiFetch } from "../../../api/client";

import type { PageResponse } from "../../../api/types";

import type {
  MentionUser,
  MentionSearchFilters,
} from "../types";

export function searchUsers(
  filters: MentionSearchFilters,
  signal?: AbortSignal
): Promise<PageResponse<MentionUser>> {

  const params = new URLSearchParams();

  params.set("q", filters.q);
  params.set("page", String(filters.page));
  params.set("size", String(filters.size));

  return apiFetch<PageResponse<MentionUser>>(
    `/users?${params.toString()}`,
    { signal }
  );
}

export async function isKnownUsername(
  username: string,
  signal?: AbortSignal
): Promise<boolean> {

  let page = 0;

  const normalizedUsername =
    username.toLowerCase();

  while (true) {

    const result = await searchUsers(
      {
        q: username,
        page,
        size: 20,
      },
      signal
    );

    const exists = result.content.some(
      (user) =>

        user.username.toLowerCase() ===
        normalizedUsername

    );

    if (exists) {
      return true;
    }

    if (
      result.last ||
      page + 1 >= result.totalPages
    ) {
      return false;
    }

    page++;

  }
}