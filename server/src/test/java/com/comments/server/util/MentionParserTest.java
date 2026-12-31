package com.comments.server.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MentionParserTest {

    private final MentionParser parser = new MentionParser();

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "No mentions here", "Contact user@example.com for details"})
    void extractUsernames_noValidMentions_returnsEmptySet(String input) {
        assertThat(parser.extractUsernames(input)).isEmpty();
    }

    @Test
    void extractUsernames_singleAndMultiple_preservesOrderAndDeduplicates() {
        Set<String> result = parser.extractUsernames("Hi @alice, please ask @bob_2 and @alice again, plus @user_123.");

        assertThat(result).containsExactly("alice", "bob_2", "user_123");
    }

    @Test
    void extractUsernames_mentionsWithPunctuation_extractsUsernameOnly() {
        Set<String> result = parser.extractUsernames("(@alice), @bob! @carol? @dave.");

        assertThat(result).containsExactly("alice", "bob", "carol", "dave");
    }

    @Test
    void extractUsernames_invalidPatterns_ignored() {
        Set<String> result = parser.extractUsernames("foo@bar @-invalid @ @alice@bob");

        assertThat(result).isEmpty();
    }
}
