import { StrictMode } from "react";
import { createRoot } from "react-dom/client";

import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";

import {
  QueryClient,
  QueryClientProvider,
} from "@tanstack/react-query";

import { ReactQueryDevtools } from "@tanstack/react-query-devtools";
import { createBrowserRouter, RouterProvider } from "react-router-dom";

import "@mantine/core/styles.css";
import "@mantine/notifications/styles.css";

import "@fontsource/inter/400.css";
import "@fontsource/inter/500.css";
import "@fontsource/inter/600.css";
import "@fontsource/inter/700.css";

import "./index.css";

import App from "./App";
import { useAuthStore } from "./features/auth/store/authStore";
import { theme } from "./theme/theme";

const root = createRoot(document.getElementById("root")!);
// Keep AppRoutes while enabling navigation blockers for unsaved drafts.
const router = createBrowserRouter([{ path: "*", element: <App /> }]);
let queryClient = new QueryClient();
let sessionId = 0;

function renderSession() {
  root.render(
    <StrictMode>
      <MantineProvider theme={theme}>
        <Notifications position="top-right" />

        <QueryClientProvider key={sessionId} client={queryClient}>
          <RouterProvider router={router} />
          {import.meta.env.DEV && <ReactQueryDevtools initialIsOpen={false} />}
        </QueryClientProvider>
      </MantineProvider>
    </StrictMode>
  );
}

const unsubscribe = useAuthStore.subscribe((state, previous) => {
  if (state.token === previous.token) return;

  // Isolate late mutation results and mounted observers from the next user.
  queryClient.clear();
  queryClient = new QueryClient();
  sessionId += 1;
  renderSession();
});

if (import.meta.hot) import.meta.hot.dispose(unsubscribe);

renderSession();
