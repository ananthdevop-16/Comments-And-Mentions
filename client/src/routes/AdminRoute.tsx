import { Navigate, Outlet } from "react-router-dom";
import { Center, Loader } from "@mantine/core";

import { useCurrentUser } from "../features/auth/hooks/useCurrentUser";

export default function AdminRoute() {

  const currentUserQuery = useCurrentUser();

  if (currentUserQuery.isPending) {
    return (
      <Center mih="50vh">
        <Loader role="status" aria-label="Loading account" />
      </Center>
    );
  }

  if (
    currentUserQuery.isError ||
    currentUserQuery.data?.role !== "ADMIN"
  ) {
    return <Navigate to="/403" replace />;
  }

  return <Outlet />;
}