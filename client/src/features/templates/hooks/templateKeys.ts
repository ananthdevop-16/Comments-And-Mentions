export const templateKeys = {
  all: ["notification-templates"] as const,
  disabled: ["notification-templates", "disabled"] as const,
  detail: (templateName: string) =>
    [...templateKeys.all, "detail", templateName] as const,
};
