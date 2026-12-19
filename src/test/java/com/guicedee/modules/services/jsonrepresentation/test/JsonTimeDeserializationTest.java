// SPDX-License-Identifier: Apache-2.0
package com.guicedee.modules.services.jsonrepresentation.test;

import com.guicedee.modules.services.jsonrepresentation.IJsonRepresentation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class JsonTimeDeserializationTest {
    private static final LocalDateTime LEAP_DAY = LocalDateTime.of(2024, 2, 29, 13, 14, 15);

    @Test
    void localDateTimeHandlesLeapDayPrecisionAndLegacyBoundaryValues() {
        assertEquals(LEAP_DAY.withNano(123_456_789),
                read("2024-02-29T13:14:15.123456789", LocalDateTime.class));
        assertEquals(LEAP_DAY, read("2024-02-29T13:14:15.E0", LocalDateTime.class));
        assertEquals(LocalDateTime.MIN, read("+1000000000-01-01T00:00:00.00000000", LocalDateTime.class));
        assertNull(read("2024-13-01T13:14:15", LocalDateTime.class));
    }

    @Test
    void timeReadersRecognizeEmptyNullTextAndZero() {
        for (var type : List.of(LocalDateTime.class, LocalDate.class, LocalTime.class,
                OffsetDateTime.class, OffsetTime.class, ZonedDateTime.class, Instant.class)) {
            for (String token : List.of("", "NULL", "0")) {
                assertNull(read(token, type), () -> type.getSimpleName() + " for token '" + token + "'");
            }
        }
    }

    @Test
    void offsetDateTimePreservesExplicitOffsetAndUsesUtcForLocalInput() {
        var expected = LEAP_DAY.atOffset(ZoneOffset.ofHoursMinutes(5, 30));
        assertEquals(expected, read("2024-02-29T13:14:15+05:30", OffsetDateTime.class));
        assertEquals(expected, read("2024-02-29T13:14:15+05:30.E0", OffsetDateTime.class));
        assertEquals(LEAP_DAY.atOffset(ZoneOffset.UTC), read("2024-02-29T13:14:15", OffsetDateTime.class));
        assertNull(read("invalid", OffsetDateTime.class));
    }

    @Test
    void offsetTimePreservesOffsetAndRejectsAnInvalidHour() {
        var expected = OffsetTime.of(13, 14, 15, 0, ZoneOffset.ofHoursMinutes(5, 30));
        assertEquals(expected, read("13:14:15+05:30", OffsetTime.class));
        assertEquals(expected, read("13:14:15+05:30.E0", OffsetTime.class));
        assertNull(read("25:14:15+05:30", OffsetTime.class));
    }

    @Test
    void zonedDateTimeKeepsRegionAndRejectsUnknownRegion() {
        var expected = LEAP_DAY.atZone(ZoneId.of("Asia/Tokyo"));
        assertEquals(expected, read("2024-02-29T13:14:15+09:00[Asia/Tokyo]", ZonedDateTime.class));
        assertEquals(expected, read("2024-02-29T13:14:15+09:00[Asia/Tokyo].E0", ZonedDateTime.class));
        assertNull(read("2024-02-29T13:14:15+09:00[Unknown/City]", ZonedDateTime.class));
    }

    @Test
    void instantUsesTheRuntimeShortFormatAndSystemZone() {
        var local = LEAP_DAY.withSecond(0);
        var expected = local.atZone(ZoneId.systemDefault()).toInstant();
        var input = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
                .withLocale(Locale.getDefault(Locale.Category.FORMAT)).format(local);
        assertEquals(expected, read(input, Instant.class));
        assertEquals(expected, read(input + ".E0", Instant.class));
        assertThrows(IllegalArgumentException.class, () -> read("invalid", Instant.class));
    }

    private static <T> T read(String value, Class<T> type) {
        var mapper = IJsonRepresentation.getObjectMapper();
        return mapper.readValue(mapper.writeValueAsString(value), type);
    }
}
