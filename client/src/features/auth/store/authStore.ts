import { create } from "zustand";
import { createJSONStorage, persist } from "zustand/middleware";
import { isTokenExpired } from "../utils/jwt";

interface AuthState {
  token: string | null;
  setToken: (token: string) => void;
  clearToken: () => void;
}

const storageKey = "comments-mentions-auth";

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      token: null,
      setToken: (token) => set({ token }),
      clearToken: () => set({ token: null }),
    }),
    {
      name: storageKey,
      storage: createJSONStorage(() => localStorage),
      partialize: ({ token }) => ({ token }),
      // Missing storage (including localStorage.clear()) means signed out.
      merge: (stored, current) => {
        const token = (stored as { token?: unknown } | undefined)?.token;
        if (token != null && (typeof token !== "string" || isTokenExpired(token))) {
          localStorage.removeItem(storageKey);
          return { ...current, token: null };
        }
        return { ...current, token: token ?? null };
      },
      onRehydrateStorage: (current) => (_, error) => {
        // Replace malformed JSON with an empty session.
        if (error) current.clearToken();
      },
    }
  )
);

function syncSession(event: StorageEvent) {
  if (
    event.storageArea === localStorage &&
    (event.key === storageKey || event.key === null)
  ) {
    // Read the latest value without writing the event back to other tabs.
    void useAuthStore.persist.rehydrate();
  }
}

window.addEventListener("storage", syncSession);
if (import.meta.hot) {
  import.meta.hot.dispose(() => window.removeEventListener("storage", syncSession));
}
