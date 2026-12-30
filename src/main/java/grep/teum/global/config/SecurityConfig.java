package grep.teum.global.config;

import grep.teum.global.exception.ErrorCode;
import grep.teum.global.exception.ErrorResponse;
import grep.teum.global.security.JwtAuthenticationFilter;
import grep.teum.global.security.JwtProvider;
import grep.teum.global.security.OAuth2FailureHandler;
import grep.teum.global.security.OAuth2SuccessHandler;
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
    private final OAuth2SuccessHandler oAuth2SuccessHandler;
    private final OAuth2FailureHandler oAuth2FailureHandler;

    public SecurityConfig(
            @Value("${teum.cors.allowed-origins}") List<String> allowedOrigins,
            JsonMapper jsonMapper,
            JwtProvider jwtProvider,
            OAuth2SuccessHandler oAuth2SuccessHandler,
            OAuth2FailureHandler oAuth2FailureHandler) {
        this.allowedOrigins = allowedOrigins;
        this.jsonMapper = jsonMapper;
        this.jwtProvider = jwtProvider;
        this.oAuth2SuccessHandler = oAuth2SuccessHandler;
        this.oAuth2FailureHandler = oAuth2FailureHandler;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .authorizeHttpRequests(auth -> auth.requestMatchers(
                                "/api/public/**",
                                // /error는 서버가 에러 응답을 만들 때 내부에서 거치는 경로라 막으면 에러가 401로 바뀐다
                                "/error",
                                // 구글 로그인 시작 주소와 구글이 돌려보내는 주소. oauth2Login이 처리한다
                                "/oauth2/authorization/**",
                                "/login/oauth2/code/**",
                                // Swagger 문서 화면. prod에서는 application-prod.yml에서 문서 자체를 끈다
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                // 배포 후 서버가 살아 있는지 확인하는 주소
                                "/actuator/health",
                                // 오목 대전 WebSocket 입구. 브라우저 WebSocket은 Authorization 헤더를 못 붙여서 JWT는 핸들러 쪽에서 직접 확인한다
                                "/ws",
                                // 친구와 1:1 채팅 WebSocket. 오목처럼 연결할 때 주소의 토큰을 확인한다
                                "/api/chat/friends/ws")
                        .permitAll()
                        .requestMatchers(
                                "/api/admin/**",
                                // health 제외 Actuator 주소는 관리자만
                                "/actuator/**")
                        .hasRole("ADMIN")
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .denyAll())
                // 구글 로그인. 구글에서 돌아오면 성공은 OAuth2SuccessHandler, 실패는 OAuth2FailureHandler가 처리한다
                .oauth2Login(
                        oauth2 -> oauth2.successHandler(oAuth2SuccessHandler).failureHandler(oAuth2FailureHandler))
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
