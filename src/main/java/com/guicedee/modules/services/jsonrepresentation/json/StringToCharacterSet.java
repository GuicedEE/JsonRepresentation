// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.json;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import com.google.common.base.Strings;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deserializes a JSON string into a set of characters.
 */
public class StringToCharacterSet extends ValueDeserializer<Set<Character>> {
    private static final Pattern JAVA_ESCAPE = Pattern.compile(
            "\\\\(?:u++\\+?[0-9a-fA-F]{4}|[0-3][0-7]{2}|[0-7]{1,2}|.)?", Pattern.DOTALL);

    /**
     * Converts the JSON string into a linked set of characters.
     *
     * @param p the parser positioned at a scalar value
     * @param ctxt the deserialization context
     * @return a set of characters in encounter order
     */
    @Override
    public Set<Character> deserialize(JsonParser p, DeserializationContext ctxt) {
        Set<Character> chars = new LinkedHashSet<>();
        String value = p.getValueAsString();
        if (Strings.isNullOrEmpty(value)) {
            return chars;
        }
        value = JAVA_ESCAPE.matcher(value)
                .replaceAll(match -> Matcher.quoteReplacement(unescapeJava(match.group())));
        value.chars().forEach(a -> chars.add((char) a));

        return chars;
    }

    private static String unescapeJava(String escape) {
        if (escape.length() == 1) {
            return "";
        }
        return switch (escape.charAt(1)) {
            case 'u' -> escape.length() == 2 ? "u"
                    : String.valueOf((char) Integer.parseInt(escape.substring(escape.length() - 4), 16));
            case 'b', 't', 'n', 'f', 'r', '"', '\'', '\\',
                    '0', '1', '2', '3', '4', '5', '6', '7' -> escape.translateEscapes();
            default -> escape.substring(1);
        };
    }
}
