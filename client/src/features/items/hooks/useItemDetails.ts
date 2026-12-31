import { useMemo } from "react";
import type { PageResponse } from "../../../api/types";
import { useQuery, useQueryClient } from "@tanstack/react-query";

import { getItemById } from "../api/itemsApi";

import { itemKeys } from "./useItems";

import type { ItemResponse } from "../types";

export function useItemDetails(
  itemType: string,
  itemId: number,
  initialItem?: ItemResponse
) {

  const client = useQueryClient();
  // Seed a new detail query from the newest matching list page, retaining
  // its timestamp so a stale page still triggers the normal refresh.
  const seed = useMemo(() => {
    const pages = client.getQueryCache().findAll({ queryKey: itemKeys.lists() });
    let item = initialItem;
    let updatedAt = 0;
    for (const { state } of pages) {
      if (state.isInvalidated || state.dataUpdatedAt <= updatedAt) continue;
      const page = state.data as PageResponse<ItemResponse> | undefined;
      const match = page?.content.find((row) =>
        row.id === itemId && row.type.toLowerCase() === itemType.toLowerCase()
      );
      if (match) {
        item = match;
        updatedAt = state.dataUpdatedAt;
      }
    }
    return { item, updatedAt };
  }, [client, initialItem, itemId, itemType]);

  return useQuery({

    queryKey: itemKeys.detail(
      itemType,
      itemId
    ),

    queryFn: ({ signal }) =>
      getItemById(
        itemType,
        itemId,
        signal
      ),

    enabled:

      itemType.trim().length > 0 &&

      Number.isSafeInteger(itemId) &&

      itemId > 0,

    initialData: seed.item,

    initialDataUpdatedAt: seed.updatedAt,

    staleTime: 30 * 1000,

  });

}