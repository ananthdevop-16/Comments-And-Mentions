export interface MentionUser {
  id: number;
  username: string;
  displayName: string;
}

export interface MentionSearchFilters {
  q: string;
  page: number;
  size: number;
}