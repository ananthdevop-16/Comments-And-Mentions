import { useState } from "react";
import { Button, Group, Select, SimpleGrid, TextInput } from "@mantine/core";
import { useMentionSearch } from "../../mentions/hooks/useMentionSearch";
import { statuses } from "../types";

export interface FilterValues {
  status: string;
  userId: string;
  from: string;
  to: string;
}

interface Props {
  today: string;
  initial: FilterValues;
  recipientLabel?: string;
  onApply: (values: FilterValues, label?: string) => void;
  onReset: () => void;
}

export default function NotificationFilters({ initial, today, recipientLabel, onApply, onReset }: Props) {
  const [values, setValues] = useState(initial);
  const [recipient, setRecipient] = useState(
    initial.userId
      ? { value: initial.userId, label: recipientLabel ?? "User #" + initial.userId }
      : null
  );
  const [search, setSearch] = useState("");
  const lookup = useMentionSearch(search === recipient?.label ? null : search);
  const options = lookup.users.map((user) => ({
    value: String(user.id),
    label: user.displayName + " (@" + user.username + ")",
  }));
  if (recipient && (!search || search === recipient.label)) {
    options.unshift(recipient);
  }

  const reversed = values.from && values.to && values.from > values.to;
  const futureMessage = "Choose today or an earlier date.";
  const fromError = values.from > today ? futureMessage : undefined;
  const toError = values.to > today ? futureMessage
    : reversed ? "Choose the same day or a later date." : undefined;
  const searching = lookup.isSearching || lookup.isDebouncing;

  return (
    <form onSubmit={(event) => {
      event.preventDefault();
      if (!fromError && !toError) onApply(values, recipient?.label);
    }}>
      <SimpleGrid cols={{ base: 1, sm: 2, lg: 4 }} spacing="md">
        <Select label="Status" placeholder="All statuses" clearable
          data={[...statuses]} clearButtonProps={{ tabIndex: 0, "aria-hidden": false, "aria-label": "Clear status" }} value={values.status || null}
          onChange={(status) => setValues({ ...values, status: status ?? "" })} />
        <Select label="Recipient" placeholder="Search name or username"
          searchable clearable clearButtonProps={{ tabIndex: 0, "aria-hidden": false, "aria-label": "Clear recipient" }} data={options} value={values.userId || null}
          onSearchChange={setSearch}
          filter={({ options }) => options}
          nothingFoundMessage={lookup.hasSearchError ? null : searching ? "Searching…" : search ? "No recipients found" : "Type to search"}
          error={lookup.hasSearchError ? "Unable to search recipients." : undefined}
          onChange={(value, option) => {
            setRecipient(value ? option : null);
            setValues({ ...values, userId: value ?? "" });
          }} />
        <TextInput type="date" label="From" value={values.from} max={today}
          errorProps={{ role: "alert" }} error={fromError}
          onChange={(event) => setValues({ ...values, from: event.currentTarget.value })} />
        <TextInput type="date" label="To" value={values.to} max={today}
          errorProps={{ role: "alert" }} error={toError}
          onChange={(event) => setValues({ ...values, to: event.currentTarget.value })} />
      </SimpleGrid>
      <Group mt="lg" gap="sm">
        <Button type="submit" disabled={!!fromError || !!toError}>Apply filters</Button>
        <Button type="button" variant="default" onClick={onReset}>Reset filters</Button>
      </Group>
    </form>
  );
}
