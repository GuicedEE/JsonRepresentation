// SPDX-License-Identifier: Apache-2.0
module com.guicedee.jsonrepresentation.test {
    requires com.guicedee.jsonrepresentation;
    requires com.guicedee.client;
    requires org.junit.jupiter.api;
    requires tools.jackson.databind;
    requires com.fasterxml.jackson.annotation;
    requires java.logging;

    uses com.guicedee.client.services.IJsonCodec;
    uses com.guicedee.client.services.lifecycle.IGuiceModule;
    uses com.guicedee.client.services.lifecycle.IGuicePreStartup;
    uses com.guicedee.client.services.lifecycle.IGuicePreDestroy;

    exports com.guicedee.modules.services.jsonrepresentation.test.reset;

    opens com.guicedee.modules.services.jsonrepresentation.test.reset to
            tools.jackson.databind;
    opens com.guicedee.modules.services.jsonrepresentation.test to
            org.junit.platform.commons,
            tools.jackson.databind;
}
