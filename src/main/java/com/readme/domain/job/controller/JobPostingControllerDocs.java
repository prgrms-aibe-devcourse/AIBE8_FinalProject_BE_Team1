package com.readme.domain.job.controller;

import com.readme.domain.job.dto.response.JobFolderListResponse;
import com.readme.domain.job.dto.response.JobPostingFileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

/**
 * JobPostingController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface JobPostingControllerDocs {

    @Operation(summary = "채용공고 폴더 목록", description = "사람인 폴더 안의 직군 폴더 4개와 신입·경력 파일. 공고가 없는 파일도 준다. hackerNews는 아직 null")
    @SecurityRequirements
    ResponseEntity<JobFolderListResponse> getFolders();

    @Operation(
            summary = "채용공고 파일 내용",
            description = "마감일이 가까운 순 최대 200개(상시채용은 맨 뒤)를 지역 구역으로 묶어 준다. "
                    + "경력 무관 공고는 신입·경력 파일에 모두 들어간다. 값이 없거나 틀리면 400 INVALID_JOB_FILTER")
    @SecurityRequirements
    ResponseEntity<JobPostingFileResponse> getPostingFile(
            @Parameter(description = "직군", example = "BACKEND") String category,
            @Parameter(description = "경력", example = "NEW") String career);
}
