import { Alert, Button, Center, Loader, Text, Title } from "@mantine/core";
import { ApiError } from "../../../api/errors";
import { MENTION_EMAIL_TEMPLATE_NAME } from "../constants";
import { useNotificationTemplate } from "../hooks/useNotificationTemplate";
import TemplateEditor from "../components/TemplateEditor";
import classes from "../components/TemplateEditor.module.css";

export default function EmailTemplatesPage() {
  const query = useNotificationTemplate(MENTION_EMAIL_TEMPLATE_NAME);
  const missing = query.error instanceof ApiError && query.error.status === 404;
  const template = query.data;
  const matches = template?.name === MENTION_EMAIL_TEMPLATE_NAME;

  return (
    <>
      <Title order={1} className={classes.title}>Email templates</Title>
      <Text className={classes.subtitle}>
        Customize the email people receive when they’re mentioned in a comment.
      </Text>
      {query.isPending && <Center mih={240}><Loader role="status" aria-label="Loading template" /></Center>}
      {(query.isError || (template && !matches)) && (
        <Alert mb="lg" color="red" title={missing || (template && !matches)
          ? "Mention email template not found" : "Unable to load the email template"}>
          {matches && "Your draft is still available. "}
          <Button variant="light" loading={query.isFetching} onClick={() => query.refetch()}>
            Retry
          </Button>
        </Alert>
      )}
      {matches && <TemplateEditor template={template} />}
    </>
  );
}
