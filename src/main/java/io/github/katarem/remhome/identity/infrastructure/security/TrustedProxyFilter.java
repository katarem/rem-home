package io.github.katarem.remhome.identity.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.web.filter.GenericFilterBean;

/**
 * First filter of every request: when the TCP peer is not a trusted proxy, hides the {@code Forwarded},
 * {@code X-Forwarded-*} and identity headers, so a client that reaches rem-home directly can neither impersonate a user
 * nor change the scheme, host or prefix rem-home believes it is served at.
 *
 * <p>It is a plain filter (not {@code OncePerRequestFilter}) on purpose: it must also wrap error and async dispatches.
 */
final class TrustedProxyFilter extends GenericFilterBean {

    private final TrustedProxies trustedProxies;
    private final Set<String> hiddenHeaderNames;

    TrustedProxyFilter(TrustedProxies trustedProxies, Collection<String> identityHeaderNames) {
        this.trustedProxies = trustedProxies;
        this.hiddenHeaderNames = identityHeaderNames.stream()
                .map(name -> name.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest httpRequest && !trustedProxies.isTrusted(request.getRemoteAddr())) {
            chain.doFilter(new UntrustedPeerRequest(httpRequest), response);
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isHidden(String headerName) {
        var name = headerName.toLowerCase(Locale.ROOT);
        return name.equals("forwarded") || name.startsWith("x-forwarded-") || hiddenHeaderNames.contains(name);
    }

    private final class UntrustedPeerRequest extends HttpServletRequestWrapper {

        UntrustedPeerRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getHeader(String name) {
            return isHidden(name) ? null : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return isHidden(name) ? Collections.emptyEnumeration() : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            var visibleNames = Collections.list(super.getHeaderNames()).stream()
                    .filter(name -> !isHidden(name))
                    .toList();
            return Collections.enumeration(visibleNames);
        }

        @Override
        public long getDateHeader(String name) {
            return isHidden(name) ? -1 : super.getDateHeader(name);
        }

        @Override
        public int getIntHeader(String name) {
            return isHidden(name) ? -1 : super.getIntHeader(name);
        }
    }
}
