// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.json;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/**
 * Lenient primitive boolean deserializer that defaults to false for unknown values.
 */
public class StringToBool extends ValueDeserializer<Object> {
    /**
     * Deserializes a primitive boolean from a JSON scalar value.
     *
     * @param p the parser positioned at a scalar value
     * @param ctxt the deserialization context
     * @return the parsed boolean value
     */
    @Override
    public Object deserialize(JsonParser p, DeserializationContext ctxt) {
        String value = p.getValueAsString();
        return convert(value);
    }

    /**
     * Converts a string value into a primitive boolean.
     *
     * @param value the input string
     * @return true for truthy values, false otherwise
     */
    public boolean convert(String value) {
        Boolean bValue = new StringToBoolean().convert(value);
        if (bValue == null) {
            return false;
        } else {
            return bValue;
        }
    }
}
