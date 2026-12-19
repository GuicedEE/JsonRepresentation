// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.test;

import com.guicedee.client.services.IJsonCodec;
import com.guicedee.client.services.lifecycle.IGuicePreDestroy;
import com.guicedee.client.services.lifecycle.IGuicePreStartup;
import com.guicedee.client.utils.JsonRepresentation;
import com.guicedee.modules.services.jsonrepresentation.IJsonRepresentation;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.guicedee.client.services.lifecycle.IGuiceModule;
import com.guicedee.modules.services.jsonrepresentation.ObjectBinderKeys;
import com.guicedee.modules.services.jsonrepresentation.test.reset.ResetCodecFixture;
import com.guicedee.modules.services.jsonrepresentation.test.reset.ResetWidget;
import com.guicedee.vertx.spi.json.GuicedVertxJsonCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

import java.lang.ref.WeakReference;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Owner-level evidence for the JSON representation lifecycle reset (GuicedEE/Services#172).
 * <p>
 * Each case drives the production lifecycle providers discovered through the module descriptor: the pre-startup that
 * captures the caller's mappers, and the pre-destroy that restores them and clears the Vert.x codec cache.
 * Generations A and B install different serializers and different discovery classloaders.
 */
class JsonLifecycleResetTest {
    @TempDir
    Path directory;

    private ClassLoader originalLoader;
    private ObjectMapper baseline;

    private static IGuicePreStartup<?> startup() {
        return ServiceLoader.load(IGuicePreStartup.class).stream()
                .filter(provider -> provider.type().getSimpleName().equals("ObjectMapperBinder"))
                .findFirst()
                .orElseThrow()
                .get();
    }

    private static IGuicePreDestroy<?> destroy() {
        return ServiceLoader.load(IGuicePreDestroy.class).stream()
                .filter(provider -> provider.type().getSimpleName().equals("ObjectMapperBinder"))
                .findFirst()
                .orElseThrow()
                .get();
    }

    /** A fresh injector per generation, as the lifecycle creates one: the JavaScript mapper is bound at configure time. */
    private static ObjectMapper javaScriptMapper() {
        return jsonInjector().getInstance(ObjectBinderKeys.JavascriptObjectMapper);
    }

    private static Injector jsonInjector() {
        var module = ServiceLoader.load(IGuiceModule.class).stream()
                .filter(provider -> provider.type().getSimpleName().equals("ObjectMapperBinder"))
                .findFirst()
                .orElseThrow()
                .get();
        return Guice.createInjector((com.google.inject.Module) module);
    }

    private static SimpleModule serializer(String marker) {
        var module = new SimpleModule("reset-" + marker);
        module.addSerializer(ResetWidget.class, new ValueSerializer<ResetWidget>() {
            @Override
            public void serialize(ResetWidget value, JsonGenerator generator, SerializationContext context) {
                generator.writeString(marker + ":" + value.name);
            }
        });
        return module;
    }

    @BeforeEach
    void captureCallerState() {
        originalLoader = Thread.currentThread().getContextClassLoader();
        destroy().onDestroy();
        JsonRepresentation.clearProvider();
        baseline = IJsonRepresentation.getObjectMapper();
    }

    @AfterEach
    void restoreCallerState() {
        try {
            destroy().onDestroy();
        } finally {
            Thread.currentThread().setContextClassLoader(originalLoader);
            JsonRepresentation.clearProvider();
        }
    }

    @Test
    void generationBNeverSeesGenerationASerializerAndCallerMappersAreRestored() {
        var widget = new ResetWidget();
        var vertxCodec = new GuicedVertxJsonCodec();
        assertEquals("{\"name\":\"widget\"}", IJsonRepresentation.getObjectMapper().writeValueAsString(widget));

        startup().onStartup();
        assertNotSame(baseline, IJsonRepresentation.getObjectMapper(), "A runs on a derived mapper, not the caller's");
        assertEquals("{\"name\":\"widget\"}", vertxCodec.toString(widget, false));
        IJsonRepresentation.registerModule(serializer("A"));
        assertEquals("\"A:widget\"", JsonRepresentation.require().write(widget));
        assertEquals("\"A:widget\"", vertxCodec.toString(widget, false));
        assertEquals("\"A:widget\"", IJsonRepresentation.getObjectMapper().writeValueAsString(widget));
        assertEquals("\"A:widget\"", javaScriptMapper().writeValueAsString(widget));

        destroy().onDestroy();
        assertSame(baseline, IJsonRepresentation.getObjectMapper(), "destroy restores the caller's mapper");
        assertEquals("{\"name\":\"widget\"}", JsonRepresentation.require().write(widget));
        assertEquals("{\"name\":\"widget\"}", vertxCodec.toString(widget, false), "Vert.x cache no longer serves A");

        startup().onStartup();
        IJsonRepresentation.registerModule(serializer("B"));
        assertEquals("\"B:widget\"", JsonRepresentation.require().write(widget));
        assertEquals("\"B:widget\"", vertxCodec.toString(widget, false));
        assertEquals("\"B:widget\"", javaScriptMapper().writeValueAsString(widget));

        destroy().onDestroy();
        assertSame(baseline, IJsonRepresentation.getObjectMapper());
        assertEquals("{\"name\":\"widget\"}", vertxCodec.toString(widget, false));
    }

    /** Only this test registers a serializer for it, because a pre-startup registration becomes caller baseline. */
    public static final class CallerWidget {
        public String name = "caller-widget";
    }

    private static SimpleModule callerSerializer(String marker) {
        var module = new SimpleModule("reset-caller-" + marker);
        module.addSerializer(CallerWidget.class, new ValueSerializer<CallerWidget>() {
            @Override
            public void serialize(CallerWidget value, JsonGenerator generator, SerializationContext context) {
                generator.writeString(marker + ":" + value.name);
            }
        });
        return module;
    }

    @Test
    void callerModuleRegisteredBeforeStartupSurvivesEveryGenerationButGenerationModulesDoNot() {
        var widget = new CallerWidget();
        // Registered with no active generation: this is the caller's own baseline for the rest of the process.
        IJsonRepresentation.registerModule(callerSerializer("caller"));
        var callerMapper = IJsonRepresentation.getObjectMapper();
        for (var generation : new String[] {"A", "B"}) {
            startup().onStartup();
            assertEquals("\"caller:caller-widget\"", IJsonRepresentation.getObjectMapper().writeValueAsString(widget),
                    generation + " inherits the caller's module");
            IJsonRepresentation.registerModule(callerSerializer(generation));
            assertEquals("\"" + generation + ":caller-widget\"",
                    IJsonRepresentation.getObjectMapper().writeValueAsString(widget));
            destroy().onDestroy();
            assertSame(callerMapper, IJsonRepresentation.getObjectMapper());
            assertEquals("\"caller:caller-widget\"", IJsonRepresentation.getObjectMapper().writeValueAsString(widget));
        }
    }

    @Test
    void destroyIsIdempotentAndSafeBeforeAnyStartup() {
        destroy().onDestroy();
        destroy().onDestroy();
        assertSame(baseline, IJsonRepresentation.getObjectMapper());
        startup().onStartup();
        var first = IJsonRepresentation.getObjectMapper();
        startup().onStartup();
        assertSame(first, IJsonRepresentation.getObjectMapper(), "a repeated startup does not stack baselines");
        destroy().onDestroy();
        destroy().onDestroy();
        assertSame(baseline, IJsonRepresentation.getObjectMapper());
    }

    @Test
    void destroyReleasesGenerationMapperFromBothTheSharedAndTheVertxCodecCaches() throws Exception {
        startup().onStartup();
        IJsonRepresentation.registerModule(serializer("A"));
        var generationMapper = new WeakReference<>(IJsonRepresentation.getObjectMapper());
        // Populate the Vert.x derived-mapper cache from A's shared mapper.
        assertEquals("\"A:widget\"", new GuicedVertxJsonCodec().toString(new ResetWidget(), false));
        destroy().onDestroy();
        for (int attempt = 0; attempt < 50 && generationMapper.get() != null; attempt++) {
            System.gc();
            Thread.sleep(50);
        }
        assertNull(generationMapper.get(), "A's mapper is still reachable after destroy");
    }

    @Test
    void codecProviderSelectionFollowsEachGenerationsClassloaderAfterTheProviderCacheIsCleared() throws Exception {
        var widget = new ResetWidget();
        var services = directory.resolve("generation-b/META-INF/services");
        Files.createDirectories(services);
        Files.writeString(services.resolve(IJsonCodec.class.getName()), ResetCodecFixture.class.getName() + "\n");

        assertTrue(JsonRepresentation.require().write(widget).contains("widget"));
        assertFalse(JsonRepresentation.require().write(widget).contains(ResetCodecFixture.MARKER));

        // ServiceLoader ignores class-path providers that live in a named module, so B gets its own copy of the
        // fixture class, defined by a child-first loader in an unnamed module.
        var fixtureName = ResetCodecFixture.class.getName();
        var fixtureClass = fixtureName.replace('.', '/') + ".class";
        var copied = directory.resolve("generation-b").resolve(fixtureClass);
        Files.createDirectories(copied.getParent());
        try (var bytes = ResetCodecFixture.class.getResourceAsStream("/" + fixtureClass)) {
            Files.write(copied, bytes.readAllBytes());
        }
        try (var generationB = new URLClassLoader(new URL[] {directory.resolve("generation-b").toUri().toURL()}, originalLoader) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!name.equals(fixtureName)) return super.loadClass(name, resolve);
                synchronized (getClassLoadingLock(name)) {
                    var loaded = findLoadedClass(name);
                    return loaded != null ? loaded : findClass(name);
                }
            }
        }) {
            Thread.currentThread().setContextClassLoader(generationB);
            // The selection is cached for the generation, so a new loader alone changes nothing.
            assertFalse(JsonRepresentation.require().write(widget).contains(ResetCodecFixture.MARKER));
            // Teardown clears the cache (see GuiceContext#destroy); B then selects its own provider.
            JsonRepresentation.clearProvider();
            assertEquals(ResetCodecFixture.MARKER, JsonRepresentation.require().write(widget));
        }

        Thread.currentThread().setContextClassLoader(originalLoader);
        JsonRepresentation.clearProvider();
        assertFalse(JsonRepresentation.require().write(widget).contains(ResetCodecFixture.MARKER),
                "a later generation without B's loader does not see B's codec");
    }

    @Test
    void lifecycleProvidersAreDeclaredWithTheExpectedOrder() {
        assertEquals(Integer.MIN_VALUE, startup().sortOrder());
        assertEquals(Integer.MAX_VALUE, destroy().shutdownSortOrder());
        var provided = IJsonRepresentation.class.getModule().getDescriptor().provides().stream()
                .map(provides -> provides.service())
                .toList();
        assertTrue(provided.contains(IGuicePreStartup.class.getName()));
        assertTrue(provided.contains(IGuicePreDestroy.class.getName()));
        assertTrue(provided.contains(IJsonCodec.class.getName()));
    }

    @Test
    void injectorProvidesDistinctJsonAndJavaScriptWritersAndLenientReaders() {
        var injector = jsonInjector();
        var mapper = injector.getInstance(ObjectBinderKeys.DefaultObjectMapper);
        assertSame(IJsonRepresentation.getObjectMapper(), mapper);
        var value = Map.of("state", BindingState.READY);
        var json = injector.getInstance(ObjectBinderKeys.JSONObjectWriter).writeValueAsString(value);
        var javaScript = injector.getInstance(ObjectBinderKeys.JavaScriptObjectWriter).writeValueAsString(value);
        assertTrue(json.contains("\n"));
        assertTrue(javaScript.contains("\n"));
        assertTrue(json.contains("\"state\""));
        assertFalse(javaScript.contains("\"state\""));
        assertEquals(mapper.readTree(json), mapper.readTree(javaScript));
        assertEquals("{\"state\":\"ready\"}",
                injector.getInstance(ObjectBinderKeys.JSONObjectWriterTiny).writeValueAsString(value));
        assertEquals("{state:\"ready\"}",
                injector.getInstance(ObjectBinderKeys.JavaScriptObjectWriterTiny).writeValueAsString(value));

        for (var key : List.of(ObjectBinderKeys.JSONObjectReader, ObjectBinderKeys.JavaScriptObjectReader)) {
            var reader = injector.getInstance(key);
            var item = "{name:'widget', unknown:true}";
            SamplePojo[] fromScalar = reader.forType(SamplePojo[].class).readValue(item);
            assertEquals(1, fromScalar.length);
            assertEquals("widget", fromScalar[0].getName());
            assertNull(reader.forType(SamplePojo.class).readValue("[]"));
        }
        assertEquals(BindingState.READY, mapper.readValue("\"ReAdY\"", BindingState.class));
        assertNull(injector.getInstance(ObjectBinderKeys.JavascriptObjectMapper)
                .readValue("\"ReAdY\"", BindingState.class));
    }

    @Test
    void nullModuleRegistrationKeepsBothSharedMappers() {
        var javaScriptBefore = javaScriptMapper();
        IJsonRepresentation.registerModule(null);
        assertSame(baseline, IJsonRepresentation.getObjectMapper());
        assertSame(javaScriptBefore, javaScriptMapper());
    }

    enum BindingState {
        READY;

        @Override
        public String toString() {
            return "ready";
        }
    }
}
