export interface ActiveMention {
  query: string;
  start: number;
  end: number;
}

export function getActiveMention(
  text: string,
  cursor: number
): ActiveMention | null {

  const textBeforeCursor =
    text.slice(0, cursor);//Hello @ana please check this->Hello @ana

  const match = textBeforeCursor.match(
    /(?:^|[^\w.@%+-])@([a-zA-Z0-9_]*)$/
  );

  if (
    !match ||
    match.index === undefined ||
    match.index + match[0].length !== cursor
  ) {
    return null;
  }

  const query = match[1];

  const start =
    cursor - query.length - 1;//Because you also need to include the @ symbol.(-1)

  let end = cursor;

  while (//Hello @an│anth please check (if the cursor is here ,The query is only "an", but when selecting another username, you need to replace the entire @ananth, not just @an.)
    end < text.length &&
    /[a-zA-Z0-9_]/.test(text[end])
  ) {
    end++;
  }

  if (text[end] === "@") {//This prevents malformed or adjacent mentions from being treated as valid.Hello @ana│@rahul(to avoid )
    return null;
  }

  return {
    query,
    start,
    end,
  };
}

export function insertMention(
  text: string,
  mention: ActiveMention,
  username: string
): {

  value: string;
  cursor: number;

} {

  const beforeMention =
    text.slice(0, mention.start);

  const afterMention =
    text.slice(mention.end);

  const selectedMention =
    `@${username}`;

  const separator =
    afterMention.length === 0 ||
    !/^[\s.,!?;:)\]]/.test(afterMention)
      ? " "
      : "";

  const value =
    beforeMention +
    selectedMention +
    separator +
    afterMention;

  const cursor =
    beforeMention.length +
    selectedMention.length +
    separator.length;//The cursor should be positioned immediately after the inserted mention

  return {
    value,
    cursor,
  };
}

export interface MentionToken {

  username: string;

  start: number;

  end: number;

}

export function extractMentionTokens(
  text: string
): MentionToken[] {

  const pattern =
    /(?<![\w.@%+-])@([a-zA-Z0-9_]+)(?![\w@])/g;

  return Array.from(
    text.matchAll(pattern)
  ).map((match) => ({

    username: match[1],

    start: match.index!,

    end: match.index! + match[0].length,

  }));
}