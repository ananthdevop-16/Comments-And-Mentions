import {
  Button,
  Center,
  Stack,
  Text,
  Title,
  ThemeIcon,
} from "@mantine/core";

import { IconShieldOff } from "@tabler/icons-react";

import { useNavigate } from "react-router-dom";

export default function ForbiddenPage() {

  const navigate = useNavigate();

  return (
    <Center component="main" mih="100dvh" p="lg">

      <Stack align="center" gap="md">

        <ThemeIcon
          size={80}
          radius="xl"
          color="red"
          variant="light"
        >
          <IconShieldOff size={40} />
        </ThemeIcon>

        <Title order={1} size={64}>
          403
        </Title>

        <Title order={2}>
          Access denied
        </Title>

        <Text c="dimmed" ta="center">
          You do not have permission to access this page.
        </Text>

        <Button onClick={() => navigate("/tasks", {
          replace: true,
        })}>
          Back to tasks
        </Button>

      </Stack>

    </Center>
  );
}