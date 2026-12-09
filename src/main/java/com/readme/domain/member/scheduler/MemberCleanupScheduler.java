package com.readme.domain.member.scheduler;

import com.readme.domain.member.service.MemberService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 탈퇴한 지 2주가 지난 회원의 개인정보를 매일 비운다. (회원·계정 정책 「회원 탈퇴」)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MemberCleanupScheduler {

    private final MemberService memberService;

    // 사용자가 적은 새벽 4시 (서버 시간)
    @Scheduled(cron = "0 0 4 * * *")
    public void clearWithdrawnMembers() {
        int count = memberService.clearWithdrawnMembers(LocalDateTime.now());
        log.info("탈퇴 2주 지난 회원 {}명의 개인정보를 비웠다", count);
    }
}
