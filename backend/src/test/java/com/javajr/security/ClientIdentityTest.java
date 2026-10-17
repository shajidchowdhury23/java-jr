package com.javajr.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.javajr.config.SecurityProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIdentityTest {

    private static ClientIdentity identity(boolean trustForwarded) {
        return new ClientIdentity(new SecurityProperties(30, 120, 3, trustForwarded, 262144));
    }

    private static MockHttpServletRequest request(String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    @Test
    void usesTheConnectionAddressByDefaultEvenIfAHeaderIsSent() {
        assertEquals("10.0.0.1", identity(false).of(request("1.2.3.4")));
    }

    @Test
    void usesTheLastForwardedAddressWhenTheProxyIsTrusted() {
        assertEquals("5.6.7.8", identity(true).of(request("1.2.3.4, 5.6.7.8")));
    }

    @Test
    void ignoresAMalformedForwardedHeader() {
        assertEquals("10.0.0.1", identity(true).of(request("not an address; drop table")));
    }

    @Test
    void fallsBackWhenThereIsNoForwardedHeader() {
        assertEquals("10.0.0.1", identity(true).of(request(null)));
    }
}