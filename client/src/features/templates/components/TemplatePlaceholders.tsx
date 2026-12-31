import { Button, Text, Title } from "@mantine/core";
import { TEMPLATE_PLACEHOLDERS } from "../constants";
import classes from "./TemplateEditor.module.css";

interface Props {
  onInsert: (token: string) => void;
  disabled: boolean;
}

export default function TemplatePlaceholders({ onInsert, disabled }: Props) {
  return (
    <section>
      <Title order={3} size="sm" mb="xs">Insert a placeholder</Title>
      <div className={classes.tokens}>
        {TEMPLATE_PLACEHOLDERS.map(({ token, description }) => (
          <div key={token}>
            <Button type="button" size="compact-sm" variant="light" radius="md"
              aria-label={`Insert ${token}: ${description}`}
              disabled={disabled} onMouseDown={(event) => event.preventDefault()}
              onClick={() => onInsert(token)}>
              {token}
            </Button>
            <Text size="xs" c="dimmed" mt={4}>{description}</Text>
          </div>
        ))}
      </div>
    </section>
  );
}
