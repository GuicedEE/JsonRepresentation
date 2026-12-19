// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.json;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import com.google.common.base.Strings;
import lombok.extern.java.Log;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.util.logging.Level;

import static com.guicedee.modules.services.jsonrepresentation.json.StaticStrings.*;

/**
 * Lenient {@link ZonedDateTime} deserializer that accepts ISO-8601 zoned date-time strings.
 */
@Log
public class ZonedDateTimeDeserializer extends ValueDeserializer<ZonedDateTime> {
    private static final DateTimeFormatter[] formats = new DateTimeFormatter[] {
        new DateTimeFormatterBuilder()
                .append(DateTimeFormatter.ISO_ZONED_DATE_TIME)
                .parseDefaulting(ChronoField.MONTH_OF_YEAR, 1L)
                .parseDefaulting(ChronoField.DAY_OF_MONTH, 1L)
                .parseDefaulting(ChronoField.HOUR_OF_DAY, 0L)
                .parseDefaulting(ChronoField.MINUTE_OF_HOUR, 0L)
                .parseDefaulting(ChronoField.SECOND_OF_MINUTE, 0L)
                .parseDefaulting(ChronoField.NANO_OF_SECOND, 0L)
                .toFormatter()
    };

    /**
     * Deserializes a {@link ZonedDateTime} from a JSON scalar value.
     *
     * @param p the parser positioned at a scalar value
     * @param ctxt the deserialization context
     * @return the parsed zoned date-time, or null when input is empty
     */
    @Override
    public ZonedDateTime deserialize(JsonParser p, DeserializationContext ctxt) {
        String name = p.getValueAsString();
        return convert(name);
    }

    /**
     * Converts a string into a {@link ZonedDateTime}.
     *
     * @param value the input string
     * @return the parsed zoned date-time, or null when input is empty
     */
    public ZonedDateTime convert(String value) {
        if (Strings.isNullOrEmpty(value) || STRING_NULL.equalsIgnoreCase(value) || STRING_0.equals(value)) {
            return null;
        }
        if (value.contains(E)) {
            value = value.replaceAll(STRING_DOT_ESCAPED, STRING_EMPTY).substring(0, value.indexOf(E) - 1);
        }
        ZonedDateTime time = null;
        for (DateTimeFormatter format : formats) {
            try {
                time = ZonedDateTime.parse(value, format);
                break;
            } catch (DateTimeParseException _) {
                // try the next one
            }
        }
        if (time == null) {
            log.log(Level.WARNING, "Unable to determine local date from string - [" + value + "]");
        }
        return time;
    }
}
