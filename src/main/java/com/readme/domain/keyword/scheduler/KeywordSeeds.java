package com.readme.domain.keyword.scheduler;

import static com.readme.domain.keyword.dto.KeywordSeed.collect;
import static com.readme.domain.keyword.dto.KeywordSeed.match;
import static com.readme.domain.news.entity.Category.AI;
import static com.readme.domain.news.entity.Category.BIGTECH;
import static com.readme.domain.news.entity.Category.DEV;
import static com.readme.domain.news.entity.Category.SECURITY;
import static com.readme.domain.news.entity.Category.STARTUP;

import com.readme.domain.keyword.dto.KeywordSeed;
import java.util.List;

final class KeywordSeeds {

    static final List<KeywordSeed> ALL = List.of(
            collect(AI, "AI"),
            collect(AI, "LLM"),
            collect(AI, "오픈AI", "OpenAI"),
            collect(AI, "클로드", "Claude"),
            collect(AI, "제미나이", "Gemini"),
            collect(DEV, "개발자"),
            collect(DEV, "오픈소스"),
            collect(DEV, "클라우드"),
            collect(DEV, "쿠버네티스", "Kubernetes"),
            collect(DEV, "자바", "Java"),
            collect(SECURITY, "해킹"),
            collect(SECURITY, "유출"),
            collect(SECURITY, "랜섬웨어"),
            collect(SECURITY, "취약점"),
            collect(BIGTECH, "삼성전자"),
            collect(BIGTECH, "SK하이닉스", "하이닉스", "SK hynix"),
            collect(BIGTECH, "네이버", "Naver"),
            collect(BIGTECH, "카카오", "Kakao"),
            collect(BIGTECH, "엔비디아", "NVIDIA"),
            collect(STARTUP, "스타트업"),
            collect(STARTUP, "투자 유치"),
            collect(STARTUP, "시리즈A"),
            match(AI, "앤트로픽", "앤스로픽", "Anthropic"),
            match(BIGTECH, "현대차", "현대자동차"));

    private KeywordSeeds() {}
}
