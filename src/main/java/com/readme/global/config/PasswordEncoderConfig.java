package com.readme.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 비밀번호 암호화 도구. SecurityConfig에 두면, SecurityConfig가 받는 빈(구글 로그인 성공 핸들러 → AuthService)이
 * 다시 PasswordEncoder를 찾아 SecurityConfig로 돌아오는 순환 참조가 생겨 따로 둔다.
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
