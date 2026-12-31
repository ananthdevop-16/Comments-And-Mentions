import { useMemo } from "react";
import { Badge, Divider, Group, Paper, Text, Title } from "@mantine/core";
import { IconMail } from "@tabler/icons-react";
import type { UpdateNotificationTemplateRequest } from "../types";
import { placeholderPattern } from "../utils/validateTemplate";
import classes from "./TemplateEditor.module.css";

const samples: Record<string, string> = {
  "{{author}}": "Priya Shah",
  "{{itemTitle}}": "Review quarterly report",
  "{{snippet}}": "Could you check the updated figures before Friday?",
  "{{link}}": window.location.origin + "/items/task/2?commentId=45",
};

function preview(text: string) {
  return text.replace(placeholderPattern, (token) => samples[token] ?? token);
}

export default function TemplatePreview({ subject, body }: UpdateNotificationTemplateRequest) {
  const renderedBody = useMemo(() => preview(body), [body]);

  return (
    <Paper component="section" className={classes.card} withBorder radius={12}>
      <Group justify="space-between">
        <Group gap="xs">
          <IconMail size={20} />
          <Title order={2} size="lg">Live preview</Title>
        </Group>
        <Badge variant="light">Sample data</Badge>
      </Group>
      <Text size="sm" c="dimmed" mt="xs">Only a preview. No email will be sent.</Text>
      <Divider my="lg" />
      <Text size="xs" c="dimmed" mb={6}>Subject</Text>
      <Text fw={600} className={classes.message}>{preview(subject)}</Text>
      <Divider my="lg" />
      <Text size="sm" className={classes.message}>{renderedBody}</Text>
    </Paper>
  );
}
