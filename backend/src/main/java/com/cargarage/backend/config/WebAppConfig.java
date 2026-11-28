package com.cargarage.backend.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnResource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.servlet.function.RequestPredicate;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.web.servlet.function.RequestPredicates.GET;
import static org.springframework.web.servlet.function.RequestPredicates.path;

// Serves the React web app from this server, so the site and the API share one address (no CORS needed).
// The built app (index.html and its /assets folder) is copied into src/main/resources/static when the
// deployable image is built, and Spring Boot serves those files by itself. This class adds the one missing piece.
@Configuration
public class WebAppConfig {

    // React Router decides what each address shows (/my/cars, /admin/offers, ...), but the server has no
    // such files, so opening one of those links directly or refreshing the page would give a 404.
    // Every page request therefore gets index.html, and React Router shows the right screen.
    // Registered only when the built app is present: during development, Vite serves it instead.
    @Bean
    @ConditionalOnResource(resources = "classpath:static/index.html")
    public RouterFunction<ServerResponse> webAppPages() {
        RequestPredicate page = GET("/**")
                .and(path("/api/**").negate())                    // unknown API paths keep their JSON errors
                .and(path("/error").negate())
                .and(request -> !request.path().contains("."));   // real files (/assets/index-1a2b3c.js) are served as they are
        return RouterFunctions.route()
                .resource(page, new ClassPathResource("static/index.html"))
                .build();
    }
}