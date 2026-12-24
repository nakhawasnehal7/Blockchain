package com.example.certificates;

import com.example.certificates.util.HashUtil;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HashUtilTest {

    @Test
    void sha256MatchesKnownVector() {
        byte[] hash = HashUtil.sha256("abc".getBytes(StandardCharsets.UTF_8));
        assertEquals("0xba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                HashUtil.toHex(hash));
    }

    @Test
    void parseHashAcceptsWithAndWithoutPrefix() {
        String hex = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        assertEquals(32, HashUtil.parseHash(hex).length);
        assertEquals(32, HashUtil.parseHash("0x" + hex).length);
    }

    @Test
    void parseHashRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> HashUtil.parseHash("1234"));
        assertThrows(IllegalArgumentException.class, () -> HashUtil.parseHash(null));
    }
}
