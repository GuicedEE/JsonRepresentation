package com.guicedee.modules.services.jsonrepresentation.json;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import com.google.common.base.Strings;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import static com.guicedee.modules.services.jsonrepresentation.json.LocalDateTimeDeserializer.formats;
import static com.guicedee.modules.services.jsonrepresentation.json.StaticStrings.STRING_0;
import static com.guicedee.modules.services.jsonrepresentation.json.StaticStrings.STRING_NULL;

/**
 * Lenient {@link LocalTime} deserializer that accepts multiple time formats.
 */
public class LocalTimeDeserializer extends ValueDeserializer<LocalTime> {
    /**
     * Deserializes a {@link LocalTime} from a JSON scalar value.
     *
     * @param p the parser positioned at a scalar value
     * @param ctxt the deserialization context
     * @return the parsed time, or null when input is empty
     */
    @Override
    public LocalTime deserialize(JsonParser p, DeserializationContext ctxt) {
        String name = p.getValueAsString();
        return convert(name);
    }

    /**
     * Converts a string into a {@link LocalTime} by trying multiple formats.
     *
     * @param value the input string
     * @return the parsed time, or null when input is empty
     */
    public LocalTime convert(String value) {
        if (Strings.isNullOrEmpty(value) || STRING_NULL.equalsIgnoreCase(value) || STRING_0.equals(value)) {
            return null;
        }
        LocalTime time = null;
        for (DateTimeFormatter format : formats) {
            try {
                time = LocalTime.parse(value, format);
                if (time != null) {
                    break;
                }
            } catch (DateTimeParseException p) {

            }
        }

        return time;
    }
}
