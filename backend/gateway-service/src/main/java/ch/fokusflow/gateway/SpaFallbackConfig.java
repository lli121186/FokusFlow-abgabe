package ch.fokusflow.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class SpaFallbackConfig {

    @Bean
    public RouterFunction<ServerResponse> spaFallback() {
        // Match all GET requests that do NOT start with known API/service prefixes.
        java.util.function.Predicate<String> spaPathPredicate = p -> {
            if (p == null) return false;
            // skip requests that look like static assets (contain a dot, e.g. ".js", ".png")
            if (p.contains(".")) return false;
            return !p.startsWith("/api")
                && !p.startsWith("/auth")
                && !p.startsWith("/focus")
                && !p.startsWith("/reflection")
                && !p.startsWith("/notification")
                && !p.startsWith("/planner")
                && !p.startsWith("/preferences")
                && !p.startsWith("/analytics")
                && !p.startsWith("/actuator")
                && !p.startsWith("/webjars")
                && !p.startsWith("/static")
                && !p.startsWith("/favicon.ico");
        };

        return RouterFunctions.route(
            RequestPredicates.GET("/**").and(req -> spaPathPredicate.test(req.path())),
            req -> {
                ClassPathResource index = new ClassPathResource("static/index.html");
                try {
                    if (!index.exists()) {
                        return ServerResponse.notFound().build();
                    }
                } catch (Exception e) {
                    return ServerResponse.notFound().build();
                }
                return ServerResponse.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .body(BodyInserters.fromResource(index));
            }
        );
    }
}
