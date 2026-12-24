package com.placeprep.config;

import com.placeprep.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${placeprep.cors.allowed-origins}") String origins
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.allowedOrigins = Arrays.stream(origins.split(","))
                .map(String::trim)
                .toList();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(org.springframework.http.HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/",
                                "/healthz",
                                "/api/health",
                                "/api/ai/status",
                                "/api/coding/languages",
                                "/api/coding/problem/resolve",
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/google",
                                "/api/invites/preview",
                                "/api/invites/validate/**",
                                "/api/billing/status",
                                "/api/billing/webhook",
                                "/api/apk/latest",
                                "/api/apk/latest/download",
                                "/api/apk/*/download",
                                "/.well-known/**",
                                "/oauth/**",
                                "/mcp",
                                "/mcp/**",
                                "/api/mcp",
                                "/api/mcp/**",
                                "/docs/mcp/**",
                                "/uploads/**",
                                "/logo.svg",
                                "/logo.png",
                                "/favicon.svg",
                                "/favicon.ico",
                                "/favicon.png",
                                "/static/**"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) -> {
                            res.setStatus(jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"success\":false,\"message\":\"Authentication token is required.\"}");
                        })
                        .accessDeniedHandler((req, res, accessEx) -> {
                            res.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"success\":false,\"message\":\"You do not have permission to access this resource.\"}");
                        })
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> patterns = new java.util.ArrayList<>(List.of(
                "http://localhost:*",
                "http://127.0.0.1:*",
                "https://placeprep-nine.vercel.app",
                "https://placeprep.vercel.app",
                "https://mvdev.in",
                "https://www.mvdev.in",
                "https://*.mvdev.in"
        ));
        for (String origin : allowedOrigins) {
            if (origin != null && !origin.isBlank() && !patterns.contains(origin)) {
                patterns.add(origin);
            }
        }
        configuration.setAllowedOriginPatterns(patterns);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setExposedHeaders(List.of("Authorization", "WWW-Authenticate", "Content-Disposition", "MCP-Protocol-Version"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return request -> {
            if (isTopLevelOpaqueConsentFormPost(request)) {
                return null;
            }
            return source.getCorsConfiguration(request);
        };
    }

    /**
     * Embedded authorization browsers (such as Claude's OAuth popup/webview) can serialize the
     * Origin header as the opaque literal "null" on top-level HTML form POST navigations to
     * /oauth/consent. We bypass CORS enforcement strictly for that single form submission path
     * and rely on mandatory transaction-bound CSRF verification in OAuthController.consent().
     * No Access-Control-Allow-Origin header is emitted, iframe/fetch/API requests remain blocked,
     * and Origin: null stays rejected everywhere else (including /mcp, /api/**, /oauth/token).
     */
    private boolean isTopLevelOpaqueConsentFormPost(jakarta.servlet.http.HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI();
        }
        String rawUri = request.getRequestURI();
        if (!"/oauth/consent".equals(path) || (rawUri != null && (rawUri.contains(";") || rawUri.contains("..") || rawUri.contains("//")))) {
            return false;
        }
        java.util.Enumeration<String> origins = request.getHeaders("Origin");
        if (origins == null || !origins.hasMoreElements()) {
            return false;
        }
        String firstOrigin = origins.nextElement();
        if (!"null".equals(firstOrigin) || origins.hasMoreElements()) {
            return false;
        }
        String contentType = request.getContentType();
        if (contentType == null) {
            return false;
        }
        String ctLower = contentType.toLowerCase(java.util.Locale.ROOT);
        boolean isForm = ctLower.startsWith("application/x-www-form-urlencoded")
                || ctLower.startsWith("multipart/form-data");
        if (!isForm) {
            return false;
        }
        java.util.Enumeration<String> fetchModes = request.getHeaders("Sec-Fetch-Mode");
        if (fetchModes != null) {
            while (fetchModes.hasMoreElements()) {
                String val = fetchModes.nextElement();
                if (val != null && !val.isBlank() && !"navigate".equalsIgnoreCase(val.trim())) {
                    return false;
                }
            }
        }
        java.util.Enumeration<String> fetchDests = request.getHeaders("Sec-Fetch-Dest");
        if (fetchDests != null) {
            while (fetchDests.hasMoreElements()) {
                String val = fetchDests.nextElement();
                if (val != null && !val.isBlank() && !"document".equalsIgnoreCase(val.trim())) {
                    return false;
                }
            }
        }
        return true;
    }
}
