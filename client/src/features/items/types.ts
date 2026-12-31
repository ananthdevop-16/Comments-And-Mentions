export interface ItemResponse {
  id: number;
  type: string;
  title: string;
  commentCount: number;
}

export interface ItemFilters {
  page: number;
  size: number;
}