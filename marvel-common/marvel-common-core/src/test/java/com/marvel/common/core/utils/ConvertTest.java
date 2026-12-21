package com.marvel.common.core.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConvertTest {
    @Test
    void preservesLongIdsAndRejectsPartialOrOverflowingIds() {
        assertEquals(1761100000000000001L, Convert.toLong(" 1761100000000000001 "));
        assertNull(Convert.toLong("1.5"));
        assertNull(Convert.toLong("12a"));
        assertNull(Convert.toLong("9223372036854775808"));
        assertEquals(42L, Convert.toLong("bad", 42L));
        assertEquals(7, Convert.toInt("", 7));
    }

    @Test
    void distinguishesInvalidInputFromFalse() {
        assertNull(Convert.parseBoolean("invalid"));
        assertFalse(Convert.toBool("0"));
        assertTrue(Convert.toBool("yes"));
        assertTrue(Convert.toBool(null, true));
    }

    @Test
    void handlesCsvAndCollections() {
        assertArrayEquals(new Long[]{1L, 2L}, Convert.toLongArray("1, 2"));
        assertArrayEquals(new String[]{"a", "b"}, Convert.toStrArray(List.of("a", "b")));
        assertNull(Convert.toStr(null));
        assertEquals(5, Convert.convert(Integer.class, "5"));
    }

    @Test
    void shouldUseFallbackForUnrecognizedBoolean() {
        assertTrue(Convert.toBool("未知", true));
        assertFalse(Convert.toBool("否", true));
        assertNull(Convert.toBool("unknown"));
        assertNull(Convert.toBool(" "));
    }

    @Test
    void shouldSkipInvalidIdsAndRejectInvalidDates() {
        assertArrayEquals(new Long[]{2L, -3L}, Convert.toLongArray("2,,1.2,bad,-3,9223372036854775808"));
        assertArrayEquals(new Long[0], Convert.toLongArray("bad,, "));
        assertNull(Convert.toLongArray(null));
        assertNull(Convert.toDate("2025-02-29"));
        assertNull(Convert.toDate(1.5));
        assertEquals(123L, Convert.toDate(123).getTime());
        assertEquals(-1, Convert.toInt("2147483648", -1));
    }
}
