import { apiFetch } from "../../../api/client";
import { ApiError } from "../../../api/errors";

import type { PageResponse } from "../../../api/types";

import type {
  ItemResponse,
  ItemFilters,
} from "../types";

export function getItems(
  filters: ItemFilters,
  signal?: AbortSignal
): Promise<PageResponse<ItemResponse>> {

  const params = new URLSearchParams();

  params.set("page", String(filters.page));
  params.set("size", String(filters.size));

  return apiFetch<PageResponse<ItemResponse>>(
    `/items?${params.toString()}`,
    { signal }
  );
}

// export async function getItemById(
//   itemType: string,
//   itemId: number,
//   signal?: AbortSignal
// ): Promise<ItemResponse | null> {

//   let page = 0;

//   const size = 20;

//   while (true) {

//     const response = await getItems(
//       {
//         page,
//         size,
//       },
//       signal
//     );

//     const item = response.content.find(
//       (item) =>

//         item.id === itemId &&

//         item.type.toLowerCase() ===
//           itemType.toLowerCase()

//     );

//     if (item) {
//       return item;
//     }

//     if (
//       response.last ||
//       page + 1 >= response.totalPages
//     ) {
//       return null;
//     }

//     page++;

//   }
// }

export async function getItemById(
  itemType: string,
  itemId: number,
  signal?: AbortSignal
): Promise<ItemResponse | null> {
  try {
    return await apiFetch<ItemResponse>(
      `/items/${itemType}/${itemId}`,
      { signal }
    );
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      return null;
    }

    throw error;
  }
}