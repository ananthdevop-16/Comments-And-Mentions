import { Suspense } from "react";
import { Center, Loader } from "@mantine/core";
import AppRoutes from "./routes/AppRoutes";
import { useTokenExpiration } from "./features/auth/hooks/useTokenExpiration";

export default function App() {

  useTokenExpiration();

  return (
    <Suspense fallback={<Center mih="100dvh"><Loader role="status" aria-label="Loading page" /></Center>}>
      <AppRoutes />
    </Suspense>
  );
}