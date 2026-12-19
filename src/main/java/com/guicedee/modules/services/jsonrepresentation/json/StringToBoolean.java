// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.json;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import com.google.common.base.Strings;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Lenient boolean deserializer that accepts multiple string forms.
 */
public class StringToBoolean extends ValueDeserializer<Boolean> {
    public static boolean nullable = true;

    /**
     * Deserializes a boolean from a string value in the JSON payload.
     *
     * @param p the parser positioned at a scalar value
     * @param ctxt the deserialization context
     * @return the parsed Boolean value
     */
    @Override
    public @Nullable Boolean deserialize(JsonParser p, DeserializationContext ctxt) {
        return convert(p.getValueAsString());
    }

    /**
     * Converts a string value into a Boolean, returning null for unknown values
     * when {@link #nullable} is enabled.
     *
     * @param value the input string
     * @return true, false, or null depending on input and configuration
     */
    public @Nullable Boolean convert(@Nullable String value) {
        if (Strings.isNullOrEmpty(value)) {
            return null;
        }
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "1", "1.0", "y", "yes", "on", "true" -> Boolean.TRUE;
            case "0", "0.0", "no", "off", "n", "false" -> Boolean.FALSE;
            default -> nullable ? null : Boolean.FALSE;
        };
    }
}
