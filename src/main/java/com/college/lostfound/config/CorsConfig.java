package com.college.lostfound.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@Configuration
public class CorsConfig {

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
            // Handle empty or wildcard allowed-origins for easy local testing.
            // If allowedOrigins is blank or "*" or contains "*" we allow all origins
            // using allowedOriginPattern and disable credentials in that case because
            // wildcard origins cannot be used with Access-Control-Allow-Credentials=true.
            if (allowedOrigins == null || allowedOrigins.isBlank()) {
                config.setAllowCredentials(false);
                config.addAllowedOriginPattern("*");
            } else {
                String trimmed = allowedOrigins.trim();
                if ("*".equals(trimmed)) {
                    config.setAllowCredentials(false);
                    config.addAllowedOriginPattern("*");
                } else {
                    // explicit list
                    config.setAllowCredentials(true);
                    String[] parts = trimmed.split(",");
                    for (String p : parts) {
                        String origin = p.trim();
                        if (!origin.isEmpty()) {
                            if ("*".equals(origin)) {
                                config.setAllowCredentials(false);
                                config.addAllowedOriginPattern("*");
                            } else if (origin.contains("*")) {
                                // origin pattern
                                config.addAllowedOriginPattern(origin);
                            } else {
                                config.addAllowedOrigin(origin);
                            }
                        }
                    }
                }
        }
        config.addAllowedHeader("*");
        config.addAllowedMethod("*");

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }
}






