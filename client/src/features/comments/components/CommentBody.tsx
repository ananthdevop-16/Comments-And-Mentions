import { Fragment } from "react";

import { extractMentionTokens } from "../../mentions/utils/mentionUtils";

import classes from "./CommentBody.module.css";

interface CommentBodyProps {

  body: string;

  knownUsernames: ReadonlySet<string>;

}

export default function CommentBody({

  body,
  knownUsernames,

}: CommentBodyProps) {

  const tokens =
    extractMentionTokens(body);


  return (

    <div className={classes.body}>

      {tokens.map((token, index) => {

        const plainText = body.slice(
          tokens[index - 1]?.end ?? 0,
          token.start
        );

        const mentionText = body.slice(
          token.start,
          token.end
        );

        const isKnownUser =
          knownUsernames.has(
            token.username.toLowerCase()
          );

        return (

          <Fragment key={token.start}>

            {plainText}

            {isKnownUser ? (

              <span className={classes.mention}>
                {mentionText}
              </span>

            ) : (

              mentionText

            )}

          </Fragment>

        );
      })}

      {body.slice(tokens.at(-1)?.end ?? 0)}

    </div>

  );
}