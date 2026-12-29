package com.comments.server.util;

import com.comments.server.Exception.InvalidTemplateException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class TemplateRenderer {

    private static final Set<String> SUPPORTED_PLACEHOLDERS =
            Set.of(
                    "author",
                    "itemTitle",
                    "snippet",
                    "link"
            );

    //This regular expression identifies placeholders enclosed within double curly braces.
    private static final Pattern PLACEHOLDER_PATTERN =
            Pattern.compile("\\{\\{([^{}]*)\\}\\}");

    public void validateTemplate(String template) {

        if (template == null || template.isBlank()) {

            throw new InvalidTemplateException(
                    "Template must not be blank"
            );
        }

        Matcher matcher =
                PLACEHOLDER_PATTERN.matcher(template);

        while (matcher.find()) {

            String placeholder = matcher.group(1);

            if (!SUPPORTED_PLACEHOLDERS.contains(placeholder)) {

                throw new InvalidTemplateException(
                        "Unsupported placeholder: " + placeholder
                );
            }
        }

        String remainingText = matcher.replaceAll("");

        if (remainingText.contains("{{")
                || remainingText.contains("}}")) {

            throw new InvalidTemplateException(
                    "Invalid placeholder syntax"
            );
        }
    }

    public String render(
            String template,
            Map<String, String> values
    ) {

        validateTemplate(template);

        Matcher matcher =
                PLACEHOLDER_PATTERN.matcher(template);

        StringBuilder result = new StringBuilder();

        while (matcher.find()) {

            String placeholder = matcher.group(1);

            String replacement = values.get(placeholder);

            if (replacement == null) {

                throw new InvalidTemplateException(
                        "Missing value for placeholder: "
                                + placeholder
                );
            }

            matcher.appendReplacement(
                    result,
                    Matcher.quoteReplacement(replacement)
            );
        }

        matcher.appendTail(result);

        return result.toString();
    }
}