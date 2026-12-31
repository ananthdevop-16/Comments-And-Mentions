import {
  useEffect,
  useId,
  useRef,
  useState,
} from "react";

import type {
  KeyboardEvent,
} from "react";

import {
  Avatar,
  Loader,
  Popover,
  Text,
  Textarea,
  VisuallyHidden,
} from "@mantine/core";

import type { MentionUser } from "../types";

import { useMentionSearch } from "../hooks/useMentionSearch";

import {
  getActiveMention,
  insertMention,
} from "../utils/mentionUtils";

import { getInitials } from "../../../utils/getInitials";

import classes from "./MentionTextarea.module.css";

interface MentionTextareaProps {

  value: string;

  onChange: (value: string) => void;

  placeholder?: string;
  ariaLabel?: string;
  autoFocus?: boolean;
  validationError?: string;
  disabled?: boolean;
  maxLength?: number;

  inputClassName?: string;
}

export default function MentionTextarea({

  value,
  onChange,

  placeholder = "Write a comment...",
  ariaLabel = "Comment",
  autoFocus = false,
  validationError,
  disabled = false,
  maxLength = 5000,
  inputClassName,

}: MentionTextareaProps) {

  const textareaRef =
    useRef<HTMLTextAreaElement>(null);

  const listboxId = useId();

  const [focused, setFocused] =
    useState(false);

  const [cursor, setCursor] =
    useState<number | null>(null);

  const [dismissed, setDismissed] =
    useState(false);

  const [selectedIndex, setSelectedIndex] =
    useState(0);

  const [selectionError, setSelectionError] =
    useState<string | null>(null);

  const activeMention =

    focused &&
    !disabled &&
    !dismissed &&
    cursor !== null

      ? getActiveMention(value, cursor)

      : null;

  const {

    users,

    isDebouncing,
    isSearching,
    hasSearchError,

  } = useMentionSearch(

    activeMention?.query ?? null

  );

  // Keep the native multiline textbox role. The portalled listbox is linked
  // by aria-controls and aria-activedescendant while suggestions are visible.
  const showDropdown =
    activeMention !== null;

  const safeSelectedIndex =

    users.length > 0

      ? Math.min(
          selectedIndex,
          users.length - 1
        )

      : 0;

  const selectedId = users[safeSelectedIndex]?.id;
  const fieldError = validationError || (value && !value.trim()
    ? "Enter text before submitting."
    : undefined);
  const suggestions = users.length > 0
    ? `${users.length} suggestion${users.length === 1 ? "" : "s"}. Use the arrow keys to choose, Enter to insert or Escape to dismiss.`
    : hasSearchError ? "Unable to search users."
    : !activeMention?.query ? "Type a teammate?s username."
    : isDebouncing || isSearching ? "Searching users?" : "No matching users found.";

  useEffect(() => {
    if (selectedId === undefined) return;
    const list = document.getElementById(listboxId);
    const option = document.getElementById(`${listboxId}-${selectedId}`);
    if (!list || !option) return;
    const bounds = list.getBoundingClientRect();
    const row = option.getBoundingClientRect();
    if (row.top < bounds.top) list.scrollTop += row.top - bounds.top;
    else if (row.bottom > bounds.bottom) list.scrollTop += row.bottom - bounds.bottom;
  }, [listboxId, selectedId]);

  function updateCursor(
    element: HTMLTextAreaElement
  ) {

    setCursor(

      element.selectionStart ===
      element.selectionEnd

        ? element.selectionStart

        : null

    );
  }

  function handleSelectUser(
    user: MentionUser
  ) {

    if (
      !activeMention ||
      disabled
    ) {
      return;
    }

    const result = insertMention(
      value,
      activeMention,
      user.username
    );

    if (result.value.length > maxLength) {

      setSelectionError(
        "Selecting this user exceeds the character limit."
      );

      return;
    }

    onChange(result.value);

    setCursor(result.cursor);

    setSelectedIndex(0);

    setDismissed(true);

    setSelectionError(null);

    requestAnimationFrame(() => {

      textareaRef.current?.focus();

      textareaRef.current?.setSelectionRange(
        result.cursor,
        result.cursor
      );

    });
  }

  function handleKeyDown(
    event: KeyboardEvent<HTMLTextAreaElement>
  ) {

    if (!showDropdown || event.nativeEvent.isComposing) {
      return;
    }

    if (event.key === "Escape") {

      event.preventDefault();

      setDismissed(true);

      return;
    }

    if (users.length === 0) {
      return;
    }

    if (event.key === "ArrowDown") {

      event.preventDefault();

      setSelectedIndex(

        (safeSelectedIndex + 1) %
        users.length

      );

    } else if (event.key === "ArrowUp") {

      event.preventDefault();

      setSelectedIndex(

        (
          safeSelectedIndex -
          1 +
          users.length
        ) % users.length

      );

    } else if (
      event.key === "Enter" &&
      !event.shiftKey
    ) {

      event.preventDefault();

      handleSelectUser(
        users[safeSelectedIndex]
      );

    } else if (event.key === "Tab") {

      setDismissed(true);

    }
  }

  return (

    <Popover
      opened={showDropdown}
      position="bottom-start"
      withinPortal
      withRoles={false}
      floatingStrategy="fixed"
      preventPositionChangeWhenVisible={false}
      middlewares={{
        flip: true,
        shift: { padding: 8, crossAxis: true },
        size: { padding: 8 },
      }}
      width="min(300px, calc(100vw - 16px))"
      offset={4}
      zIndex={150}
      transitionProps={{ duration: 0 }}
    >
      <Popover.Target>
        <div className={classes.wrapper}>

          <Textarea

            ref={textareaRef}

            value={value}

            placeholder={placeholder}

            aria-label={ariaLabel}
            aria-required="true"
            autoFocus={autoFocus}
            error={fieldError}
            errorProps={{ role: "alert", px: "sm", pb: "xs" }}
            aria-haspopup="listbox"

            aria-autocomplete="list"

            aria-controls={
              showDropdown && users.length > 0
                ? listboxId
                : undefined
            }

            aria-activedescendant={
              showDropdown && users.length > 0
                ? `${listboxId}-${users[safeSelectedIndex].id}`
                : undefined
            }

            onChange={(event) => {

              onChange(event.currentTarget.value);

              updateCursor(event.currentTarget);

              setDismissed(false);

              setSelectedIndex(0);

              setSelectionError(null);

            }}

            onFocus={(event) => {

              setFocused(true);

              setDismissed(false);

              updateCursor(event.currentTarget);

            }}

            onBlur={() => {

              setFocused(false);

            }}

            onClick={(event) => {

              updateCursor(event.currentTarget);

              setDismissed(false);

              setSelectedIndex(0);

            }}

            onSelect={(event) => {

              updateCursor(event.currentTarget);

            }}

            onKeyDown={handleKeyDown}

            maxLength={maxLength}

            disabled={disabled}

            autosize

            minRows={3}

            maxRows={10}

            variant="unstyled"

            classNames={{
              input: inputClassName,
            }}

          />
          <VisuallyHidden role="status" aria-atomic="true">
            {showDropdown ? suggestions : ""}
          </VisuallyHidden>
        </div>
      </Popover.Target>
      {activeMention && (
        <Popover.Dropdown className={classes.dropdown}>
          <Text className={classes.dropdownTitle}>
            MENTION TEAMMATE
          </Text>

          {users.length === 0 && (
            <div className={classes.status}>
              {(isDebouncing || isSearching) && <Loader size="xs" aria-hidden />}
              <Text size="sm">{suggestions}</Text>
            </div>
          )}

          {users.length > 0 && (

            <div
              id={listboxId}
              role="listbox"
              aria-label="Mention suggestions"
              className={classes.options}
            >

              {users.map((user, index) => (

                <div

                  key={user.id}

                  id={`${listboxId}-${user.id}`}

                  role="option"
                  aria-label={`${user.displayName}, @${user.username}`}

                  aria-selected={
                    index === safeSelectedIndex
                  }

                  className={`${classes.option} ${
                    index === safeSelectedIndex
                      ? classes.selected
                      : ""
                  }`}

                  onMouseEnter={() => {

                    setSelectedIndex(index);

                  }}

                  onMouseDown={(event) => {

                    event.preventDefault();

                  }}

                  onClick={() => {

                    handleSelectUser(user);

                  }}

                >

                  <Avatar
                    aria-hidden="true"
                    size={36}
                    radius={8}
                    className={classes.avatar}
                  >

                    {getInitials(
                      user.displayName
                    )}

                  </Avatar>

                  <div className={classes.userDetails}>

                    <Text className={classes.displayName}>
                      {user.displayName}
                    </Text>

                    <Text className={classes.username}>
                      @{user.username}
                    </Text>

                  </div>

                </div>

              ))}

            </div>

          )}

          {selectionError && (

            <Text role="alert"
              size="xs"
              c="red"
              p="xs"
            >
              {selectionError}
            </Text>

          )}

        </Popover.Dropdown>
      )}
    </Popover>
  );
}
