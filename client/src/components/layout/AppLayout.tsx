import { Suspense } from "react";
import { Outlet } from "react-router-dom";

import { Center, Loader } from "@mantine/core";

import { useCurrentUser } from "../../features/auth/hooks/useCurrentUser";

import Sidebar, { MobileNavigation } from "./Sidebar";

import Header from "./Header";

import classes from "./AppLayout.module.css";

export default function AppLayout() {

  const { data: user } = useCurrentUser();

  if (!user) {
    return (
      <Center mih="100vh">
        <Loader role="status" aria-label="Loading account" />
      </Center>
    );
  }

  return (
    <div className={classes.layout}>

      <a href="#main-content" className={classes.skipLink}>Skip to content</a>
      <Sidebar user={user} />

      <div className={classes.mainArea}>

        <Header user={user} />

        <main id="main-content" tabIndex={-1} className={classes.content}>

          <Suspense fallback={<Center mih={240}><Loader role="status" aria-label="Loading page" /></Center>}>
            <Outlet />
          </Suspense>

        </main>

      </div>

      <MobileNavigation user={user} />

    </div>
  );
}