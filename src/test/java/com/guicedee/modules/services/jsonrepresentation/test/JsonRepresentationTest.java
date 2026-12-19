// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.test;

import com.guicedee.modules.services.jsonrepresentation.IJsonRepresentation;
import com.guicedee.modules.services.jsonrepresentation.json.LocalDateTimeDeserializer;
import com.guicedee.modules.services.jsonrepresentation.json.StringToBoolean;
import com.guicedee.modules.services.jsonrepresentation.json.StringToCharacterSet;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validates the Jackson 3 migration of the JSON representation layer at runtime
 * (round-trip serialization/deserialization, custom date handling, and null omission).
 */
class JsonRepresentationTest {
    @Test
    void roundTripPreservesScalarsCollectionsAndDates() {
        SamplePojo p = new SamplePojo();
        p.setName("hello");
        p.setCount(5);
        p.setActive(true);
        p.setDate(LocalDate.of(2026, 6, 25));
        p.setTimestamp(LocalDateTime.of(2026, 6, 25, 10, 30, 0));
        p.setTags(List.of("a", "b"));

        String json = p.toJson();
        assertNotNull(json);

        SamplePojo back = new SamplePojo().fromJson(json);
        assertEquals("hello", back.getName());
        assertEquals(5, back.getCount());
        assertTrue(back.isActive());
        assertEquals(LocalDate.of(2026, 6, 25), back.getDate());
        assertEquals(LocalDateTime.of(2026, 6, 25, 10, 30, 0), back.getTimestamp());
        assertEquals(List.of("a", "b"), back.getTags());
        assertEquals(p, back);
    }

    @Test
    void localDateSerializesUsingConfiguredPattern() {
        SamplePojo p = new SamplePojo();
        p.setDate(LocalDate.of(2026, 6, 25));
        String json = p.toJson(true);
        assertTrue(json.contains("2026-06-25"), () -> "Expected ISO date in: " + json);
    }

    @Test
    void compactOutputHasNoIndentation() {
        SamplePojo p = new SamplePojo();
        p.setName("x");
        String tiny = p.toJson(true);
        assertFalse(tiny.contains("\n"), () -> "Compact JSON should not contain newlines: " + tiny);
    }

    @Test
    void nullPropertiesAreOmitted() {
        SamplePojo p = new SamplePojo();
        p.setCount(1);
        String json = p.toJson(true);
        assertFalse(json.contains("name"), () -> "NON_NULL inclusion should omit null name: " + json);
    }

    @Test
    void staticFromStringParsesLeniently() throws IOException {
        String json = "{\"name\":\"abc\",\"count\":\"3\"}";
        SamplePojo p = IJsonRepresentation.From(json, SamplePojo.class);
        assertEquals("abc", p.getName());
        assertEquals(3, p.getCount());
    }

    @Test
    void sharedMapperPreservesLenientInputAndEscapesNonAsciiOutput() throws IOException {
        SamplePojo parsed = IJsonRepresentation.From("{name:'caf\u00e9\t'}", SamplePojo.class);

        assertEquals("caf\u00e9\t", parsed.getName());
        assertTrue(parsed.toJson(true).contains("\"name\":\"caf\\u00E9\\t\""));
    }

    @Test
    void relaxedScalarsKeepBoxedNullsAndPrimitiveDefaults() {
        var mapper = IJsonRepresentation.getObjectMapper();

        assertEquals(Boolean.TRUE, mapper.readValue("\" YES \"", Boolean.class));
        assertEquals(Boolean.FALSE, mapper.readValue("\"off\"", Boolean.class));
        assertNull(new StringToBoolean().convert(""));
        boolean original = StringToBoolean.nullable;
        try {
            StringToBoolean.nullable = true;
            assertNull(mapper.readValue("\"unknown\"", Boolean.class));
            assertFalse(mapper.readValue("\"unknown\"", boolean.class));

            StringToBoolean.nullable = false;
            assertEquals(Boolean.FALSE, mapper.readValue("\"unknown\"", Boolean.class));
        } finally {
            StringToBoolean.nullable = original;
        }
        assertNull(mapper.readValue("\"\"", Integer.class));
        assertEquals(0, mapper.readValue("\"\"", int.class));
        assertEquals(-12, mapper.readValue("\"-12.9\"", int.class));
    }

    @Test
    void escapeDecodingPreservesCharacterOrderAndLegacyFallbacks() {
        assertEquals(List.of('a', '\t', 'b', 'A', 'c', '\\', '$', 'q'),
                readCharacterSet("a\\tb\\101\\uu+0063a\\\\\\$\\q\\"));
        assertEquals(List.of('u', '1', '2', '%', '6'), readCharacterSet("\\u12\\456"));
    }

    private static List<Character> readCharacterSet(String value) {
        var mapper = IJsonRepresentation.getObjectMapper();
        var json = mapper.createObjectNode().put("characters", value);
        return List.copyOf(mapper.treeToValue(json, CharacterSetFixture.class).characters);
    }

    static class CharacterSetFixture {
        @JsonDeserialize(using = StringToCharacterSet.class)
        Set<Character> characters;
    }

    @Test
    void localDateTimeTriesFallbackPatternsAndKeepsPayloadsOutOfDiagnostics() {
        var mapper = IJsonRepresentation.getObjectMapper();
        assertEquals(LocalDateTime.of(2026, 6, 25, 0, 0),
                mapper.readValue("\"2026-06-25\"", LocalDateTime.class));
        assertEquals(LocalTime.of(10, 30), mapper.readValue("\"2026-06-25T10:30:00\"", LocalTime.class));

        String invalid = "invalid date payload";
        Logger logger = Logger.getLogger(LocalDateTimeDeserializer.class.getName());
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
                // Records are captured immediately in memory.
            }

            @Override
            public void close() {
                // The handler owns no external resources.
            }
        };
        logger.addHandler(handler);
        try {
            assertNull(mapper.readValue(mapper.writeValueAsString(invalid), LocalDateTime.class));
            assertEquals(1, records.size());
            assertFalse(records.getFirst().getMessage().contains(invalid));
            assertNull(records.getFirst().getParameters());
            assertNull(records.getFirst().getThrown());
        } finally {
            logger.removeHandler(handler);
        }
    }
}
