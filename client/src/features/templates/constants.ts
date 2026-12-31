export const MENTION_EMAIL_TEMPLATE_NAME = "MENTION_EMAIL";

export const TEMPLATE_PLACEHOLDERS = [
  { token: "{{author}}", description: "Display name of the comment author" },
  { token: "{{itemTitle}}", description: "Title of the item being discussed" },
  { token: "{{snippet}}", description: "Excerpt from the comment" },
  { token: "{{link}}", description: "Link to the comment in its discussion" },
] as const;

export const TEMPLATE_MAX_LENGTH = { subject: 255, body: 10000 } as const;
