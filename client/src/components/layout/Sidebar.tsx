import { NavLink } from "react-router-dom";

import { Avatar } from "@mantine/core";

import type { CurrentUser } from "../../features/auth/types";

import { getInitials } from "../../utils/getInitials.ts";

import classes from "./Sidebar.module.css";

interface SidebarProps {
  user: CurrentUser;
}

function getNavClass({ isActive }: { isActive: boolean }) {

  return `${classes.navLink} ${
    isActive ? classes.active : ""
  }`;
}

export default function Sidebar({ user }: SidebarProps) {

  const isAdmin = user.role === "ADMIN";

  return (
    <aside className={classes.sidebar}>

      <NavLink to="/tasks" className={classes.logo}>
        C&amp;M
      </NavLink>

      <nav
        className={classes.navigation}
        aria-label="Main navigation"
      >

        {/* Workspace navigation */}

        <section className={classes.section}>

          <div className={classes.sectionLabel}>
            WORKSPACE
          </div>

          <NavLink
            to="/tasks"
            className={getNavClass}
          >
            Tasks
          </NavLink>

        </section>

        {/* Admin-only navigation */}

        {isAdmin && (

          <section className={classes.section}>

            <div className={classes.sectionLabel}>
              ADMINISTRATION
            </div>

            <NavLink
              to="/admin/notifications"
              className={getNavClass}
            >
              Notification history
            </NavLink>

            <NavLink
              to="/admin/templates"
              className={getNavClass}
            >
              Email templates
            </NavLink>

          </section>

        )}

      </nav>

      {/* Bottom profile section */}

      <div className={classes.footer}>

        <NavLink
          to="/profile"
          className={classes.profile}
        >

          <Avatar
            aria-hidden="true"
            size={40}
            radius={8}
            className={classes.avatar}
          >
            {getInitials(user.displayName)}
          </Avatar>

          <div className={classes.userDetails}>

            <div className={classes.userName}>
              {user.displayName}
            </div>

            <div className={classes.userRole}>
              {isAdmin ? "Admin" : "User"} · Profile
            </div>

          </div>

        </NavLink>

      </div>

    </aside>
  );
}

export function MobileNavigation({ user }: SidebarProps) {

  return (
    <nav
      className={classes.mobileNav}
      aria-label="Mobile navigation"
    >

      <NavLink to="/tasks" className={getNavClass}>
        Tasks
      </NavLink>

      {user.role === "ADMIN" && (
        <>
          <NavLink
            to="/admin/notifications"
            className={getNavClass}
          >
            History
          </NavLink>

          <NavLink
            to="/admin/templates"
            className={getNavClass}
          >
            Templates
          </NavLink>
        </>
      )}

    </nav>
  );
}