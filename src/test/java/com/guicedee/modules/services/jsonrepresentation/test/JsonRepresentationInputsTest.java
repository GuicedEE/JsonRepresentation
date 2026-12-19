// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.test;

import com.guicedee.modules.services.jsonrepresentation.IJsonRepresentation;
import com.guicedee.modules.services.jsonrepresentation.JsonRenderException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsonRepresentationInputsTest {
    @TempDir
    Path directory;

    @Test
    void mapperConfigurationReturnsACopyWithLenientParsingAndIsoDates() {
        var original = JsonMapper.builder().build();
        var configured = IJsonRepresentation.configureObjectMapper(original);
        String json = "{\"name\":\"sample\",\"unknown\":true,\"timestamp\":\"2026-12-15\"}";

        assertNotSame(original, configured);
        assertThrows(JacksonException.class, () -> original.readValue(json, SamplePojo.class));
        var parsed = configured.readValue(json, SamplePojo.class);
        assertEquals("sample", parsed.getName());
        assertEquals(LocalDateTime.of(2026, 12, 15, 0, 0), parsed.getTimestamp());
        assertTrue(configured.readTree(configured.writeValueAsString(parsed)).get("timestamp").isString());
    }

    @Test
    void readsObjectsFromStreamsReadersFilesAndFileUrls() throws Exception {
        String json = "{name:'sample', count:3, unknown:true}";
        var path = Files.writeString(directory.resolve("sample.json"), json);
        var expected = new SamplePojo();
        expected.setName("sample");
        expected.setCount(3);

        assertEquals(expected, IJsonRepresentation.From(input(json), SamplePojo.class));
        assertEquals(expected, IJsonRepresentation.From(new StringReader(json), SamplePojo.class));
        assertEquals(expected, IJsonRepresentation.From(path.toFile(), SamplePojo.class));
        assertEquals(expected, IJsonRepresentation.From(path.toUri().toURL(), SamplePojo.class));
        assertNull(IJsonRepresentation.From("[]", SamplePojo.class));
    }

    @Test
    void listReadersPreserveOrderAndDuplicatesAcrossInputTypes() throws Exception {
        String json = "[\"b\",\"a\",\"b\"]";
        var path = Files.writeString(directory.resolve("values.json"), json);
        var expected = List.of("b", "a", "b");

        assertEquals(expected, IJsonRepresentation.fromToList(input(json), String[].class));
        assertEquals(expected, IJsonRepresentation.fromToList(new StringReader(json), String[].class));
        assertEquals(expected, IJsonRepresentation.fromToList(path.toFile(), String[].class));
        assertEquals(expected, IJsonRepresentation.fromToList(path.toUri().toURL(), String[].class));
        assertEquals(expected, IJsonRepresentation.fromToList(json, String[].class));
        assertTrue(IJsonRepresentation.fromToList("[]", String[].class).isEmpty());

        IJsonRepresentation<String> representation = new IJsonRepresentation<>() {};
        assertEquals(expected, representation.fromJsonArray(json));
        assertIterableEquals(List.of("a", "b"), representation.fromJsonArrayUnique(json, String.class));
    }

    @Test
    void convenienceMethodsPreserveTheJacksonCauseOnFailure() throws Exception {
        var sample = new SamplePojo();
        String malformed = "[";
        assertInstanceOf(JacksonException.class,
                assertThrows(JsonRenderException.class, () -> sample.fromJson("{")).getCause());
        assertInstanceOf(JacksonException.class,
                assertThrows(JsonRenderException.class, () -> sample.fromJsonArray(malformed)).getCause());
        assertInstanceOf(JacksonException.class, assertThrows(JsonRenderException.class,
                () -> sample.fromJsonArrayUnique(malformed, SamplePojo.class)).getCause());
        assertInstanceOf(JacksonException.class, assertThrows(JsonRenderException.class,
                () -> IJsonRepresentation.fromToList(input(malformed), String[].class)).getCause());
        assertInstanceOf(JacksonException.class,
                assertThrows(JsonRenderException.class, () -> new SelfReferencingPojo().toJson()).getCause());

        var path = Files.writeString(directory.resolve("malformed.json"), malformed);
        assertThrows(JacksonException.class, () -> IJsonRepresentation.From(path.toUri().toURL(), SamplePojo.class));
        assertThrows(JacksonException.class,
                () -> IJsonRepresentation.fromToList(path.toUri().toURL(), String[].class));
    }

    private static ByteArrayInputStream input(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    static final class SelfReferencingPojo implements IJsonRepresentation<SelfReferencingPojo> {
        final SelfReferencingPojo self = this;
    }
}
