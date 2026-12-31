import { useEffect, useRef, useState } from "react";
import {
  Alert, Button, Divider, Group, Modal, Paper, Stack,
  Text, Textarea, TextInput, Title,
} from "@mantine/core";
import { useForm } from "@mantine/form";
import { notifications } from "@mantine/notifications";
import { ApiError } from "../../../api/errors";
import { TEMPLATE_MAX_LENGTH } from "../constants";
import { useDraftWarning } from "../hooks/useDraftWarning";
import { useUpdateNotificationTemplate } from "../hooks/useUpdateNotificationTemplate";
import type { NotificationTemplateResponse, UpdateNotificationTemplateRequest } from "../types";
import { validateTemplate } from "../utils/validateTemplate";
import TemplatePlaceholders from "./TemplatePlaceholders";
import TemplatePreview from "./TemplatePreview";
import classes from "./TemplateEditor.module.css";

type Values = UpdateNotificationTemplateRequest;

export default function TemplateEditor({ template }: { template: NotificationTemplateResponse }) {
  const update = useUpdateNotificationTemplate(template.name);
  const [message, setMessage] = useState("");
  const subjectRef = useRef<HTMLInputElement>(null);
  const bodyRef = useRef<HTMLTextAreaElement>(null);
  const active = useRef<keyof Values | null>(null);
  const saving = useRef(false);

  const form = useForm<Values>({
    initialValues: { subject: template.subject, body: template.body },
    validateInputOnChange: true,
    validate: {
      subject: (value) => validateTemplate("subject", value),
      body: (value) => validateTemplate("body", value),
    },
    onValuesChange: () => setMessage(""),
  });
  const dirty = form.isDirty();
  const blocker = useDraftWarning(dirty);
  const { setInitialValues, reset, getInitialValues } = form;

  // A background refresh can advance a clean form, but never replace a draft.
  useEffect(() => {
    const baseline = getInitialValues();
    if (dirty || saving.current ||
        (baseline.subject === template.subject && baseline.body === template.body)) return;
    setInitialValues({ subject: template.subject, body: template.body });
    reset();
  }, [template, dirty, getInitialValues, setInitialValues, reset]);

  function restore({ subject, body }: Values) {
    setInitialValues({ subject, body });
    reset();
    setMessage("");
  }

  function insert(token: string) {
    const field = active.current ?? "body";
    const input = field === "subject" ? subjectRef.current : bodyRef.current;
    if (!input || saving.current) return;
    // Textarea selection offsets refer to the browser's LF-normalized value.
    const value = input.value;
    const start = active.current ? input.selectionStart ?? value.length : value.length;
    const end = active.current ? input.selectionEnd ?? start : start;
    const next = value.slice(0, start) + token + value.slice(end);
    if (next.length > TEMPLATE_MAX_LENGTH[field]) {
      setMessage("There isn’t enough space in the " + field + " for that placeholder.");
      input.focus();
      return;
    }
    active.current = field;
    form.setFieldValue(field, next);
    const caret = start + token.length;
    requestAnimationFrame(() => {
      input.focus();
      input.setSelectionRange(caret, caret);
    });
  }

  const canSave = dirty && !update.isPending && form.isValid() &&
    Object.keys(form.errors).length === 0;

  function save(values: Values) {
    if (saving.current || !canSave) return;
    saving.current = true;
    setMessage("");
    update.mutate(values, {
      onSuccess: (saved) => {
        restore(saved);
        notifications.show({
          color: "green",
          message: "Mention email template saved.",
          role: "status",
          closeButtonProps: { "aria-label": "Dismiss notification" },
        });
      },
      onError: (error) => {
        if (error instanceof ApiError) {
          const errors = error.errors.filter(({ field }) => field === "subject" || field === "body");
          for (const { field, message } of errors) form.setFieldError(field, message);
          if (errors.length) {
            const field = errors[0].field === "subject" ? subjectRef : bodyRef;
            requestAnimationFrame(() => field.current?.focus());
          } else {
            setMessage(error.message);
          }
        } else {
          setMessage("Unable to save the template. Check your connection and try again.");
        }
      },
      onSettled: () => { saving.current = false; },
    });
  }

  return (
    <div className={classes.layout}>
      <Paper withBorder radius={12} className={classes.card}>
        <form onSubmit={(event) => form.onSubmit(save)(event)}>
          <Stack gap="lg">
            <Group justify="space-between">
              <Title order={2} size="lg">Mention email</Title>
              {dirty && <Text role="status" size="sm" c="var(--app-warning)">Unsaved changes</Text>}
            </Group>
            <TextInput {...form.getInputProps("subject")} ref={subjectRef}
              label="Subject" aria-required="true" readOnly={update.isPending} maxLength={TEMPLATE_MAX_LENGTH.subject}
              onFocus={() => { active.current = "subject"; }}
              onPaste={(event) => {
                // A single-line input strips newlines before change validation.
                if (/[\r\n]/.test(event.clipboardData.getData("text/plain"))) {
                  event.preventDefault();
                  setMessage("Paste a single line for the subject. The subject is unchanged.");
                }
              }}
              inputWrapperOrder={["label", "input", "description", "error"]}
              description={form.values.subject.length + " / " + TEMPLATE_MAX_LENGTH.subject} />
            <Textarea {...form.getInputProps("body")} ref={bodyRef}
              label="Body" aria-required="true" rows={11} readOnly={update.isPending} maxLength={TEMPLATE_MAX_LENGTH.body}
              onFocus={() => { active.current = "body"; }}
              inputWrapperOrder={["label", "input", "description", "error"]}
              description={form.values.body.length + " / " + TEMPLATE_MAX_LENGTH.body} />
            <TemplatePlaceholders onInsert={insert} disabled={update.isPending} />
            {message && <Alert color="red" role="alert">{message}</Alert>}
            <Divider />
            <Group gap="sm">
              <Button type="submit" loading={update.isPending} disabled={!canSave}>Save</Button>
              <Button type="button" variant="default" disabled={update.isPending || !dirty}
                onClick={() => restore(template)}>Reset</Button>
            </Group>
          </Stack>
        </form>
      </Paper>
      <TemplatePreview {...form.values} />
      <Modal opened={dirty && blocker.state === "blocked"} onClose={() => blocker.reset?.()}
        title="Discard unsaved changes?" closeButtonProps={{ "aria-label": "Keep editing" }}
        xOffset="sm" yOffset="sm" centered>
        <Text size="sm">Leaving this page will discard your email template draft.</Text>
        <Group className={classes.dialogActions} justify="flex-end" mt="lg">
          <Button data-autofocus variant="default" onClick={() => blocker.reset?.()}>Keep editing</Button>
          <Button color="var(--app-danger)" onClick={() => blocker.proceed?.()}>Discard and leave</Button>
        </Group>
      </Modal>
    </div>
  );
}
