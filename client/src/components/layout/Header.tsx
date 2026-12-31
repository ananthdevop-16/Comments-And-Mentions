import { Avatar } from "@mantine/core";

import {
  Link,
  useLocation,
} from "react-router-dom";

import type { CurrentUser } from "../../features/auth/types";

import { getInitials } from "../../utils/getInitials";

import classes from "./Header.module.css";

interface HeaderProps {
  user: CurrentUser;
}

function getPageTitle(pathname: string): string {

  if (pathname.startsWith("/admin/notifications")) {
    return "Notification history";
  }

  if (pathname.startsWith("/admin/templates")) {
    return "Email templates";
  }

  if (pathname.startsWith("/profile")) {
    return "Profile";
  }

  if (pathname.startsWith("/tasks/") || pathname.startsWith("/items/")) {
    return "Discussion";
  }
  
  if (pathname.startsWith("/comments/")) {
    return "Discussion";
  }
  return "Tasks";
}

export default function Header({ user }: HeaderProps) {

  const { pathname } = useLocation();

  const pageTitle = getPageTitle(pathname);

  const section = pathname.startsWith("/admin")
    ? "Administration"
    : "Workspace";

  return (
    <header className={classes.header}>

      <Link
        to="/tasks"
        className={classes.brand}
      >
        <span className={classes.desktopBrand}>
          Comments &amp; Mentions
        </span>

        <span className={classes.mobileBrand}>
          C&amp;M
        </span>

      </Link>

      <div className={classes.breadcrumb}>

        <span className={classes.section}>
          {section} /{" "}
        </span>

        <span>{pageTitle}</span>

      </div>

      <Link
        to="/profile"
        className={classes.profileLink}
        aria-label="Open profile"
      >

        <Avatar
          aria-hidden="true"
          size={36}
          radius={8}
          className={classes.avatar}
        >
          {getInitials(user.displayName)}
        </Avatar>

      </Link>

    </header>
  );
}