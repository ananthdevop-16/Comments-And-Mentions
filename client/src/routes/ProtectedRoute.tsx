import { Navigate, Outlet , useLocation} from "react-router-dom";

import {
  Alert,
  Button,
  Center,
  Loader,
  Stack,
} from "@mantine/core";

import { useAuthStore } from "../features/auth/store/authStore";
import { useCurrentUser } from "../features/auth/hooks/useCurrentUser";
import { isTokenExpired } from "../features/auth/utils/jwt";
import { useLogout } from "../features/auth/hooks/useLogout";
import { ApiError } from "../api/errors";

export default function ProtectedRoute() {

  const token = useAuthStore((state) => state.token);

  const currentUserQuery = useCurrentUser();

  const location = useLocation();

  const logout = useLogout();

  if (!token || isTokenExpired(token)) {

    return (

      <Navigate
        to="/login"
        replace
        state={{
          returnTo:
            location.pathname +
            location.search +
            location.hash,
        }}
      />

    );

  }

  if (currentUserQuery.isPending) {
    return (
      <Center mih="100vh">
        <Loader role="status" aria-label="Loading account" />
      </Center>
    );
  }

  if (currentUserQuery.isError) {

    if (
      currentUserQuery.error instanceof ApiError &&
      currentUserQuery.error.status === 403
    ) {
      return <Navigate to="/403" replace />;
    }

    return (
      <Center mih="100vh">
        <Stack>
          <Alert color="red">
            Unable to load your account information.
          </Alert>

          <Button onClick={() => currentUserQuery.refetch()}>
            Retry
          </Button>

          <Button variant="default" onClick={logout}>
            Sign out
          </Button>
        </Stack>
      </Center>
    );
  }

  return <Outlet />;
}