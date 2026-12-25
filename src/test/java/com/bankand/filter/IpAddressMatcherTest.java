package com.bankand.filter;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IpAddressMatcherTest {

    @Test
    void matchesIpv6ExactAddressAndCidr() {
        assertTrue(IpAddressMatcher.matchesAny("0:0:0:0:0:0:0:1", List.of("::1")));
        assertTrue(IpAddressMatcher.matchesAny("2001:db8::20", List.of("2001:db8::/32")));
        assertFalse(IpAddressMatcher.matchesAny("2001:db9::20", List.of("2001:db8::/32")));
    }

    @Test
    void rejectsInvalidAddressesRulesAndHostnames() {
        assertFalse(IpAddressMatcher.matchesAny("999.1.1.1", List.of("0.0.0.0/0")));
        assertFalse(IpAddressMatcher.matchesAny("localhost", List.of("127.0.0.1")));
        assertFalse(IpAddressMatcher.matchesAny("203.0.113.10", List.of("203.0.113.0/33")));
        assertFalse(IpAddressMatcher.matchesAny("203.0.113.10", List.of("example.com")));
    }
}
