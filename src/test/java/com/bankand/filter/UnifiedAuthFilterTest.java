package com.bankand.filter;

import com.bankand.config.GlobalAuthProperties;
import com.bankand.config.SensorMqProperties;
import com.bankand.config.ThirdPartyAuthProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class UnifiedAuthFilterTest {

    private ThirdPartyAuthProperties thirdpartyProps;
    private ThirdPartyAuthProperties.Platform zlws;
    private UnifiedAuthFilter filter;

    @BeforeEach
    void setUp() {
        GlobalAuthProperties globalProps = new GlobalAuthProperties();
        globalProps.setSecret("global-secret");
        thirdpartyProps = new ThirdPartyAuthProperties();
        thirdpartyProps.setTrustedProxies(List.of("127.0.0.1", "::1"));
        zlws = new ThirdPartyAuthProperties.Platform();
        zlws.setSecret("zlws-secret");
        ThirdPartyAuthProperties.Platform jdrc = new ThirdPartyAuthProperties.Platform();
        jdrc.setSecret("jdrc-secret");
        thirdpartyProps.getPlatforms().put("zlws", zlws);
        thirdpartyProps.getPlatforms().put("jdrc", jdrc);
        filter = new UnifiedAuthFilter(globalProps, thirdpartyProps, new SensorMqProperties());
    }

    @Test
    void whitelistAllowsUnsignedZlwsWithoutSecretAndPreservesBody() throws Exception {
        zlws.setSecret("");
        zlws.setWhitelistIps(List.of("203.0.113.10"));
        MockHttpServletRequest request = pushRequest("/api/thirdparty/push/zlws", "203.0.113.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> receivedBody = new AtomicReference<>();
        FilterChain chain = (servletRequest, servletResponse) -> receivedBody.set(StreamUtils.copyToString(
                ((HttpServletRequest) servletRequest).getInputStream(), StandardCharsets.UTF_8));

        filter.doFilterInternal(request, response, chain);

        assertNotEquals(401, response.getStatus());
        assertEquals("{\"deviceNo\":\"ZL-001\"}", receivedBody.get());
    }

    @Test
    void nonWhitelistAddressStillRequiresSignature() throws Exception {
        zlws.setWhitelistIps(List.of("203.0.113.10"));
        MockHttpServletRequest request = pushRequest("/api/thirdparty/push/zlws", "203.0.113.11");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void trustedNginxUsesRightmostValidForwardedAddress() throws Exception {
        zlws.setWhitelistIps(List.of("203.0.113.10"));
        MockHttpServletRequest request = pushRequest("/api/thirdparty/push/zlws", "127.0.0.1");
        request.addHeader("X-Forwarded-For", "198.51.100.20, 203.0.113.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertNotEquals(401, response.getStatus());
        verify(chain).doFilter(request, response);
    }

    @Test
    void untrustedDirectAddressCannotSpoofForwardedHeader() throws Exception {
        zlws.setWhitelistIps(List.of("203.0.113.10"));
        MockHttpServletRequest request = pushRequest("/api/thirdparty/push/zlws", "198.51.100.30");
        request.addHeader("X-Forwarded-For", "203.0.113.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void zlwsWhitelistDoesNotBypassJdrcAuthentication() throws Exception {
        zlws.setWhitelistIps(List.of("203.0.113.10"));
        MockHttpServletRequest request = pushRequest("/api/thirdparty/push/jdrc", "203.0.113.10");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertEquals(401, response.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void whitelistSupportsCidr() throws Exception {
        zlws.setWhitelistIps(List.of("203.0.113.0/24"));
        MockHttpServletRequest request = pushRequest("/api/thirdparty/push/zlws", "203.0.113.200");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilterInternal(request, response, chain);

        assertNotEquals(401, response.getStatus());
        verify(chain).doFilter(request, response);
    }

    private static MockHttpServletRequest pushRequest(String path, String remoteAddress) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(remoteAddress);
        request.setContentType("application/json");
        request.setContent("{\"deviceNo\":\"ZL-001\"}".getBytes(StandardCharsets.UTF_8));
        return request;
    }
}
