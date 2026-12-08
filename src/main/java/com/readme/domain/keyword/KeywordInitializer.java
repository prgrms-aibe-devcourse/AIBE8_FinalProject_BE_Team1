package com.readme.domain.keyword;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KeywordInitializer implements ApplicationRunner {

    private final KeywordService keywordService;

    @Override
    public void run(ApplicationArguments args) {
        keywordService.seed(KeywordSeeds.ALL);
        keywordService.loadMatcher();
    }
}
