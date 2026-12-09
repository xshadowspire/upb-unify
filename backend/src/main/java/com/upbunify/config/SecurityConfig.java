package com.upbunify.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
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
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.Arrays;
import java.util.List;

import static com.upbunify.config.ApiPathConfig.API_PREFIX;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final int BCRYPT_STRENGTH = 12;

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final HandlerExceptionResolver exceptionResolver;
    private final List<String> allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
                          @Value("${app.cors.allowed-origins}") String allowedOrigins) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.exceptionResolver = exceptionResolver;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            // 401/403 din lanțul de filtre ajung la GlobalExceptionHandler, ca să aibă și ele corp ProblemDetail.
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, e) -> exceptionResolver.resolveException(request, response, null, e))
                .accessDeniedHandler((request, response, e) -> exceptionResolver.resolveException(request, response, null, e))
            )
            .authorizeHttpRequests(auth -> auth
                // Autentificare (/auth/me verifică singur tokenul și răspunde cu 401)
                .requestMatchers(API_PREFIX + "/auth/**").permitAll()
                // Citire publică: vizitatorii văd tot, doar studenții facultății postează (PermissionService)
                .requestMatchers(HttpMethod.GET, API_PREFIX + "/posts", API_PREFIX + "/posts/**").permitAll()
                .requestMatchers(HttpMethod.GET, API_PREFIX + "/communities", API_PREFIX + "/communities/**").permitAll()
                .requestMatchers(HttpMethod.GET, API_PREFIX + "/filters", API_PREFIX + "/faculties", API_PREFIX + "/demo-inbox").permitAll()
                // Biblioteca de materiale și descărcările: și vizitatorii, până în Faza 5 (decis pe 7 decembrie).
                .requestMatchers(HttpMethod.GET, API_PREFIX + "/faculties/**", API_PREFIX + "/attachments/**").permitAll()
                // Fișiere urcate local (doar cu app.storage.provider=local)
                .requestMatchers(HttpMethod.GET, "/files/**").permitAll()
                // Infrastructură
                .requestMatchers("/error").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .anyRequest().authenticated()
            );

        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        // Frontend-ul trimite tokenul în header-ul Authorization, nu în cookie.
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
