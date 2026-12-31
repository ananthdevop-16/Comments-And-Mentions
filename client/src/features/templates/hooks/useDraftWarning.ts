import { useCallback, useEffect } from "react";
import { useBeforeUnload, useBlocker } from "react-router-dom";
import { useAuthStore } from "../../auth/store/authStore";
import { isTokenExpired } from "../../auth/utils/jwt";

export function useDraftWarning(dirty: boolean) {
  const session = useAuthStore((state) => state.token);
  const shouldWarn = useCallback(() => {
    const token = useAuthStore.getState().token;
    return dirty && !!token && token === session && !isTokenExpired(token);
  }, [dirty, session]);

  useBeforeUnload(useCallback((event: BeforeUnloadEvent) => {
    if (!shouldWarn()) return;
    event.preventDefault();
    event.returnValue = true;
  }, [shouldWarn]));

  // Logout clears the token first. A voluntary visit to /login with a live
  // session still leaves the editor, so it needs the same warning as any link.
  const blocker = useBlocker(({ currentLocation, nextLocation }) =>
    currentLocation.pathname !== nextLocation.pathname && shouldWarn()
  );

  // A pending save may finish while the leave dialog is open.
  useEffect(() => {
    if (!dirty && blocker.state === "blocked") blocker.reset();
  }, [dirty, blocker]);

  return blocker;
}
