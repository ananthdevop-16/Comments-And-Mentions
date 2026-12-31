import {
  Button,
  Center,
  Stack,
  Text,
  Title,
} from "@mantine/core";

import { useNavigate } from "react-router-dom";

export default function NotFoundPage() {

  const navigate = useNavigate();

  return (
    <Center component="main" mih="100dvh" p="lg">

      <Stack align="center" gap="md">

        <Title order={1} size={64}>
          404
        </Title>

        <Title order={2}>
          Page not found
        </Title>

        <Text c="dimmed">
          The requested page does not exist.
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