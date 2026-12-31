package com.comments.server.util;

import com.comments.server.Exception.InvalidTemplateException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TemplateRendererTest {

    private final TemplateRenderer renderer = new TemplateRenderer();

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void validateTemplate_blankOrNull_throwsInvalidTemplateException(String template) {
        assertThatThrownBy(() -> renderer.validateTemplate(template))
                .isInstanceOf(InvalidTemplateException.class)
                .hasMessage("Template must not be blank");
    }

    @Test
    void validateTemplate_unsupportedPlaceholder_throwsInvalidTemplateException() {
        assertThatThrownBy(() -> renderer.validateTemplate("Hello {{unknown}}"))
                .isInstanceOf(InvalidTemplateException.class)
                .hasMessage("Unsupported placeholder: unknown");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Hello {{author", "Hello author}}", "Hello {{author}} {{"})
    void validateTemplate_malformedPlaceholder_throwsInvalidTemplateException(String template) {
        assertThatThrownBy(() -> renderer.validateTemplate(template))
                .isInstanceOf(InvalidTemplateException.class)
                .hasMessage("Invalid placeholder syntax");
    }

    @Test
    void render_allSupportedAndRepeatedPlaceholders_replacesCorrectly() {
        String template = "{{author}} mentioned you on {{itemTitle}} ({{author}}): {{snippet}} -> {{link}}";
        Map<String, String> values = Map.of(
                "author", "Alice",
                "itemTitle", "Task #1",
                "snippet", "Cost is $100 \\ check",
                "link", "http://localhost:5173/items/task/1"
        );

        String rendered = renderer.render(template, values);

        assertThat(rendered).isEqualTo(
                "Alice mentioned you on Task #1 (Alice): Cost is $100 \\ check -> http://localhost:5173/items/task/1"
        );
    }

    @Test
    void render_missingReplacementValue_throwsInvalidTemplateException() {
        assertThatThrownBy(() -> renderer.render("Hello {{author}}", Map.of()))
                .isInstanceOf(InvalidTemplateException.class)
                .hasMessage("Missing value for placeholder: author");
    }
}
