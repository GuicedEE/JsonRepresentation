// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.test.reset;

import com.guicedee.client.services.IJsonCodec;

import java.lang.reflect.Type;

/**
 * A replacement codec discovered only through a disposable classloader, used to prove that provider selection is
 * re-evaluated for every Guiced generation.
 */
public final class ResetCodecFixture implements IJsonCodec {
    public static final String MARKER = "fixture-codec";

    @Override
    public Integer sortOrder() {
        return -1000;
    }

    @Override
    public String write(Object value) {
        return MARKER;
    }

    @Override
    public <T> T read(String json, Type type) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <T> T convert(Object value, Type type) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void update(Object target, Object source) {
        throw new UnsupportedOperationException();
    }
}
