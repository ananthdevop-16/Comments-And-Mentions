package com.comments.server.util;

import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MentionParser {

    private static final Pattern MENTION_PATTERN =
            Pattern.compile(
                    "(?<![\\w.@%+\\-])@([a-zA-Z0-9_]+)(?![\\w@])"
            );

    public Set<String> extractUsernames(String body) {

        Set<String> usernames = new LinkedHashSet<>();

        if (body == null || body.isBlank()) {

            return usernames;
        }

        Matcher matcher = MENTION_PATTERN.matcher(body);

        while (matcher.find()) {

            usernames.add(matcher.group(1));
        }

        return usernames;
    }
}