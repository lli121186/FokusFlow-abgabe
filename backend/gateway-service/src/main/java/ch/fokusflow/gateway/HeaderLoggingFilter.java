package ch.fokusflow.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Set;

@Component
public class HeaderLoggingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(HeaderLoggingFilter.class);
    private static final Set<String> SENSITIVE_HEADERS = Set.of(
            "authorization",
            "cookie",
            "set-cookie",
            "proxy-authorization",
            "x-api-key"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, org.springframework.cloud.gateway.filter.GatewayFilterChain chain) {
        try {
            String path = exchange.getRequest().getURI().getPath();
            log.info("[HeaderLoggingFilter] Request {} -> Headers:", path);
            exchange.getRequest().getHeaders().forEach((k, v) -> log.info("  Req Header: {}: {}", k, redact(k, v)));
        } catch (Exception e) {
            log.warn("[HeaderLoggingFilter] error logging request headers", e);
        }

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            try {
                String path = exchange.getRequest().getURI().getPath();
                log.info("[HeaderLoggingFilter] Response for {} -> Status: {}", path, exchange.getResponse().getStatusCode());
                exchange.getResponse().getHeaders().forEach((k, v) -> log.info("  Resp Header: {}: {}", k, redact(k, v)));
                List<String> cookies = exchange.getResponse().getHeaders().getOrDefault("Set-Cookie", List.of());
                if (!cookies.isEmpty()) {
                    cookies.forEach(c -> log.info("  Set-Cookie: <redacted>"));
                } else {
                    log.info("  Set-Cookie: <none>");
                }
            } catch (Exception e) {
                log.warn("[HeaderLoggingFilter] error logging response headers", e);
            }
        }));
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 10;
    }

    private Object redact(String headerName, List<String> values) {
        return SENSITIVE_HEADERS.contains(headerName.toLowerCase()) ? "<redacted>" : values;
    }
}
