import {
  Alert,
  Box,
  Button,
  Paper,
  PasswordInput,
  Stack,
  Text,
  TextInput,
  Title,
} from "@mantine/core";

import { useForm } from "@mantine/form";

import {
  IconAlertCircle,
  IconLock,
  IconMessages,
  IconUser,
} from "@tabler/icons-react";


import { useLogin } from "../hooks/useLogin";
import { ApiError } from "../../../api/errors";

import type { LoginRequest } from "../types";

import classes from "./LoginPage.module.css";

export default function LoginPage() {



  const loginMutation = useLogin();

  const form = useForm<LoginRequest>({
    name: "login",
    initialValues: {
      username: "",
      password: "",
    },

    validate: {
      username: (value) =>
        value.trim().length === 0
          ? "Username is required"
          : null,

      password: (value) =>
        value.length === 0
          ? "Password is required"
          : null,
    },
  });

  function handleSubmit(values: LoginRequest) {

    loginMutation.mutate(
      {
        username: values.username.trim(),
        password: values.password,
      }
    );
  }

  function getErrorMessage(): string {

    const error = loginMutation.error;

    if (error instanceof ApiError) {

      if (error.status === 401) {
        return "Invalid username or password.";
      }

      if (error.status === 429) {
        return "Too many login attempts. Please try again later.";
      }

      if (error.status >= 500) {
        return "Server unavailable. Please try again later.";
      }
    }

    return "Unable to sign in. Please try again.";
  }

  return (
    <Box component="main" className={classes.page}>

      <Box className={classes.container}>

        <Box className={classes.brand}>

          <Box className={classes.logo}>
            <IconMessages size={25} stroke={1.8} />
          </Box>

          <Text className={classes.brandName}>
            Comments & Mentions
          </Text>

        </Box>

        <Paper
          className={classes.card}
          radius={12}
          withBorder
        >

          <Stack gap="lg">

            <Box>
              <Title order={1} className={classes.title}>
                Welcome back
              </Title>

              <Text
                c="dimmed"
                size="sm"
                mt={6}
              >
                Sign in to your workspace. 
              </Text>
            </Box>

            {loginMutation.isError && (
              <Alert
                color="red"
                variant="light"
                icon={<IconAlertCircle size={18} />}
                title="Sign in failed"
              >
                {getErrorMessage()}
              </Alert>
            )}

            <form onSubmit={form.onSubmit(handleSubmit, (errors) => {
              const field = errors.username ? "username" : "password";
              requestAnimationFrame(() => form.getInputNode(field)?.focus());
            })}>

              <Stack gap="md">

                <TextInput
                  label="Username"
                  aria-required="true"
                  placeholder="Enter your username"
                  leftSection={<IconUser size={18} />}
                  autoComplete="username"
                  size="md"
                  disabled={loginMutation.isPending}
                  {...form.getInputProps("username")}
                />

                <PasswordInput
                  label="Password"
                  aria-required="true"
                  aria-invalid={!!form.errors.password}
                  visibilityToggleFocusable
                  placeholder="Enter your password"
                  leftSection={<IconLock size={18} />}
                  autoComplete="current-password"
                  size="md"
                  disabled={loginMutation.isPending}
                  {...form.getInputProps("password")}
                />

                <Button
                  type="submit"
                  fullWidth
                  size="md"
                  mt="sm"
                  loading={loginMutation.isPending}
                >
                  Sign in
                </Button>

              </Stack>

            </form>

          </Stack>

        </Paper>

      </Box>

    </Box>
  );
}