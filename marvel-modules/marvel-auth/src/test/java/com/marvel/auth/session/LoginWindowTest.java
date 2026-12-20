package com.marvel.auth.session;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LoginWindowTest {
    @Test
    void onlyOverlappingCommittedChangesInvalidateLogin() {
        var window = new LoginWindow();
        try (var old = window.begin(); var other = window.begin()) {
            window.completed(Set.of(1L), window.beforeCommit(), false);
            long cutoff = window.beforeCommit();
            window.completed(Set.of(2L), cutoff, true);
            assertTrue(old.invalidated(2L));
            assertFalse(other.invalidated(1L));
            try (var fresh = window.begin()) {
                assertTrue(fresh.start() > cutoff);
                assertFalse(fresh.invalidated(2L));
            }
        }
    }
}
