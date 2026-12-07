package com.readme.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @Scheduled 메서드를 켠다. 수집·정리 스케줄러는 각 도메인에 만든다.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {}
