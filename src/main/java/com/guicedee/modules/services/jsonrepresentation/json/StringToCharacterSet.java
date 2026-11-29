package com.guicedee.modules.services.jsonrepresentation.json;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import com.google.common.base.Strings;
import org.apache.commons.lang3.StringEscapeUtils;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Deserializes a JSON string into a set of characters.
 */
public class StringToCharacterSet extends ValueDeserializer<Set<Character>> {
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
        value = StringEscapeUtils.unescapeJava(value);
        value.chars().forEach(a -> chars.add((char) a));

        return chars;
    }
}
