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
}
