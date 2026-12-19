// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.test;

import com.guicedee.vertx.spi.json.GuicedVertxJsonFactory;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.DecodeException;
import io.vertx.core.json.EncodeException;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GuicedVertxJsonCodecTest {
    private final GuicedVertxJsonFactory factory = new GuicedVertxJsonFactory();

    @Test
    void factorySuppliesASharedCodecWithHighestPriority() {
        assertEquals(Integer.MIN_VALUE, factory.order());
        assertSame(factory.codec(), new GuicedVertxJsonFactory().codec());
    }

    @Test
    void untypedConversionsAdaptContainersAndPreserveScalars() {
        var codec = factory.codec();
        var object = new JsonObject().put("name", "sample");
        var array = new JsonArray().add("sample");

        assertEquals(object, codec.fromString("{\"name\":\"sample\"}", Object.class));
        assertEquals(array, codec.fromBuffer(Buffer.buffer("[\"sample\"]"), Object.class));
        assertEquals(array, codec.fromValue(List.of("sample"), Object.class));
        assertEquals("sample", codec.fromString("\"sample\"", Object.class));
        assertNull(codec.fromBuffer(Buffer.buffer("null"), Object.class));
        assertEquals("sample", codec.fromValue("sample", String.class));
    }

    @Test
    void typedContainersRoundTripThroughStringAndBufferEncoders() {
        var codec = factory.codec();
        var object = new JsonObject().put("name", "sample");
        var array = new JsonArray().add("sample");
        var bytes = Buffer.buffer(new byte[] {0, 1, (byte) 255});

        String pretty = codec.toString(object, true);
        assertTrue(pretty.contains("\n"));
        assertEquals(object, codec.fromString(pretty, JsonObject.class));
        assertEquals("{\"name\":\"sample\"}", codec.toString(object, false));
        assertEquals(object, codec.fromValue(Map.of("name", "sample"), JsonObject.class));
        assertEquals(array, codec.fromBuffer(codec.toBuffer(array, true), JsonArray.class));
        assertEquals("[\"sample\"]", codec.toBuffer(array, false).toString());
        assertEquals("\"AAH/\"", codec.toString(bytes, false));
        assertEquals(bytes, codec.fromBuffer(codec.toBuffer(bytes, false), Buffer.class));
        assertNull(codec.fromString("null", JsonObject.class));
        assertNull(codec.fromString("null", JsonArray.class));
        assertNull(codec.fromString("null", Buffer.class));
    }

    @Test
    void codecKeepsJacksonCausesWhenDecodingOrEncodingFails() {
        var codec = factory.codec();
        var bad = new JsonRepresentationInputsTest.SelfReferencingPojo();
        assertInstanceOf(JacksonException.class,
                assertThrows(DecodeException.class, () -> codec.fromString("{", Object.class)).getCause());
        assertInstanceOf(JacksonException.class, assertThrows(DecodeException.class,
                () -> codec.fromBuffer(Buffer.buffer("["), Object.class)).getCause());
        assertInstanceOf(JacksonException.class,
                assertThrows(EncodeException.class, () -> codec.toString(bad, true)).getCause());
        assertInstanceOf(JacksonException.class,
                assertThrows(EncodeException.class, () -> codec.toBuffer(bad, false)).getCause());
    }
}
