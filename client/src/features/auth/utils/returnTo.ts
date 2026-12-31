export function getReturnTo(
  state: unknown
): string {

  if (!state || typeof state !== "object") {
    return "/tasks";
  }

  const returnTo = (
    state as { returnTo?: unknown }
  ).returnTo;

  if (
    typeof returnTo !== "string" ||
    !returnTo.startsWith("/") ||
    returnTo.startsWith("//") ||
    returnTo.includes("\\")
  ) {
    return "/tasks";
  }

  try {

    const url = new URL(
      returnTo,
      window.location.origin
    );

    if (
      url.origin !== window.location.origin ||
      url.pathname === "/login"
    ) {
      return "/tasks";
    }

    return (
      url.pathname +
      url.search +
      url.hash
    );

  } catch {

    return "/tasks";

  }

}