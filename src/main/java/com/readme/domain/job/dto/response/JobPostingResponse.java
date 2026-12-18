package com.readme.domain.job.dto.response;

import java.time.LocalDate;

// 상세 화면이 없어 공고를 누르면 link(원문)를 새 탭으로 연다. deadline이 null이면 상시채용이다
public record JobPostingResponse(Long id, String company, String title, LocalDate deadline, String link) {}
