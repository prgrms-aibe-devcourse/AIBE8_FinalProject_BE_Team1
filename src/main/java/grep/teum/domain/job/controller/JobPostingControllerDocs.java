package grep.teum.domain.job.controller;

import grep.teum.domain.job.dto.response.JobFolderListResponse;
import grep.teum.domain.job.dto.response.JobPostingFileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * JobPostingController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface JobPostingControllerDocs {

    @Operation(summary = "채용공고 폴더 목록", description = "dev(개발)·etc(그 외) 폴더와 그 안의 직무 파일 10개. 공고가 없는 파일도 준다")
    @SecurityRequirements
    ResponseEntity<JobFolderListResponse> getFolders();

    @Operation(summary = "기술스택 목록", description = "기술스택 필터에 보여 줄 이름. 공고의 stacks 값과 같은 이름이다")
    @SecurityRequirements
    ResponseEntity<List<String>> getStacks();

    @Operation(
            summary = "채용공고 파일 내용",
            description = "마감일이 가까운 순 최대 200개(상시채용은 맨 뒤, 나중에 저장한 공고 먼저)를 지역 구역으로 묶어 준다. 마감이 지난 공고는 주지 않는다. "
                    + "상시채용은 deadline이 null이고, 기술스택이 없는 공고는 stacks가 빈 목록이다. 값이 없거나 틀리면 400 INVALID_JOB_FILTER")
    @SecurityRequirements
    ResponseEntity<JobPostingFileResponse> getPostingFile(
            @Parameter(description = "직무", example = "BACKEND") String category);
}
