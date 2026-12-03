package com.readme.global.config;

import com.readme.global.exception.ErrorCode;
import com.readme.global.exception.ErrorResponse;
import com.readme.global.security.JwtAuthenticationFilter;
import com.readme.global.security.JwtProvider;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class SecurityConfig {

    private final List<String> allowedOrigins;
    private final JsonMapper jsonMapper;
    private final JwtProvider jwtProvider;

    public SecurityConfig(
            @Value("${readme.cors.allowed-origins}") List<String> allowedOrigins,
            JsonMapper jsonMapper,
            JwtProvider jwtProvider) {
        this.allowedOrigins = allowedOrigins;
        this.jsonMapper = jsonMapper;
        this.jwtProvider = jwtProvider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // /error는 서버가 에러 응답을 만들 때 내부에서 거치는 경로라 막으면 에러가 401로 바뀐다
                .authorizeHttpRequests(auth -> auth.requestMatchers("/api/public/**", "/error")
                        .permitAll()
                        // Swagger 문서 화면. prod에서는 application-prod.yml에서 문서 자체를 끈다
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**")
                        .permitAll()
                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .denyAll())
                // 로그인하지 않은 요청은 401, 권한이 없는 요청은 403. 응답 모양은 GlobalExceptionHandler와 같다
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, e) ->
                                writeErrorResponse(response, ErrorCode.UNAUTHORIZED_EXCEPTION))
                        .accessDeniedHandler(
                                (request, response, e) -> writeErrorResponse(response, ErrorCode.FORBIDDEN_EXCEPTION)));
        // 경로 규칙을 검사하기 전에 Access Token으로 로그인한 사용자를 찾는다
        http.addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Security 필터에서 막힌 요청은 컨트롤러까지 가지 않아 GlobalExceptionHandler를 거치지 않으므로 여기서 직접 쓴다
    private void writeErrorResponse(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getWriter(), ErrorResponse.from(errorCode));
    }

    private CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
