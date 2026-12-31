import {
  Navigate,
  Outlet,
  useLocation,
} from "react-router-dom";

import { useAuthStore } from "../features/auth/store/authStore";

import { isTokenExpired } from "../features/auth/utils/jwt";

import { getReturnTo } from "../features/auth/utils/returnTo";

export default function PublicRoute() {

  const token = useAuthStore(
    (state) => state.token
  );

  const location = useLocation();

  if (token && !isTokenExpired(token)) {

    return (

      <Navigate
        to={getReturnTo(location.state)}
        replace
      />

    );

  }

  return <Outlet />;

}