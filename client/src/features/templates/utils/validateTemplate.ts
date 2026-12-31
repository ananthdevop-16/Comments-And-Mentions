import { TEMPLATE_MAX_LENGTH, TEMPLATE_PLACEHOLDERS } from "../constants";
import type { UpdateNotificationTemplateRequest } from "../types";

export const placeholderPattern = /\{\{[^{}]*\}\}/g;
const supported = new Set<string>(TEMPLATE_PLACEHOLDERS.map(({ token }) => token));

// Java Character.isWhitespace excludes nonbreaking spaces.
function isBlank(value: string) {
  for (const char of value) {
    const code = char.charCodeAt(0);
    if ((code >= 9 && code <= 13) || (code >= 28 && code <= 31)) continue;
    if (!/[\u0020\u1680\u2000-\u2006\u2008-\u200a\u2028\u2029\u205f\u3000]/.test(char)) {
      return false;
    }
  }
  return true;
}

export function validateTemplate(
  field: keyof UpdateNotificationTemplateRequest,
  value: string
): string | null {
  const label = field === "subject" ? "Subject" : "Body";
  if (isBlank(value)) return label + " must not be blank.";
  if (value.length > TEMPLATE_MAX_LENGTH[field]) {
    return label + " must not exceed " + TEMPLATE_MAX_LENGTH[field] + " characters.";
  }

  // Match TemplateRenderer's check for leftover delimiter pairs.
  for (const token of value.match(placeholderPattern) ?? []) {
    if (!supported.has(token)) return "Unsupported placeholder: " + token;
  }
  if (/\{\{|\}\}/.test(value.replace(placeholderPattern, ""))) {
    return "Invalid placeholder syntax. Use the placeholders listed below.";
  }
  if (field === "subject" && /[\r\n]/.test(value)) {
    return "Subject must not contain line breaks.";
  }
  return null;
}
