import { Avatar, Button, Divider, Paper, Text, Title } from "@mantine/core";
import { IconLogout } from "@tabler/icons-react";

import { getInitials } from "../../../utils/getInitials";
import { useCurrentUser } from "../hooks/useCurrentUser";
import { useLogout } from "../hooks/useLogout";
import classes from "./ProfilePage.module.css";

export default function ProfilePage() {
  const { data: user } = useCurrentUser();
  const logout = useLogout();

  // ProtectedRoute provides the account loader, error message and retry action.
  if (!user) return null;

  return (
    <>
      <Title order={1} className={classes.title}>Your profile</Title>
      <Text className={classes.subtitle}>
        Manage your session and view your account details.
      </Text>

      <Paper withBorder radius={12} className={classes.card}>
        <div className={classes.identity}>
          <Avatar size={72} radius={8} className={classes.avatar} aria-hidden>
            {getInitials(user.displayName)}
          </Avatar>
          <Title order={2} className={classes.name}>{user.displayName}</Title>
        </div>

        <Divider color="var(--app-border)" />
        <dl className={classes.details}>
          <dt>Username</dt>
          <dd>{user.username}</dd>
          <dt>Role</dt>
          <dd>{user.role === "ADMIN" ? "Administrator" : "User"}</dd>
        </dl>
        <Divider color="var(--app-border)" />

        <Button
          variant="default"
          w={144}
          h={40}
          radius={8}
          mt="lg"
          className={classes.signOut}
          leftSection={<IconLogout size={18} aria-hidden />}
          onClick={logout}
        >
          Sign out
        </Button>
      </Paper>
    </>
  );
}
