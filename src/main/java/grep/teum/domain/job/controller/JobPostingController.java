package grep.teum.domain.job.controller;

import grep.teum.domain.job.dto.response.JobFolderListResponse;
import grep.teum.domain.job.dto.response.JobPostingFileResponse;
import grep.teum.domain.job.service.JobPostingService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/job-postings")
public class JobPostingController implements JobPostingControllerDocs {

    private final JobPostingService jobPostingService;

    @Override
    @GetMapping("/folders")
    public ResponseEntity<JobFolderListResponse> getFolders() {
        return ResponseEntity.ok(jobPostingService.getFolders());
    }

    @Override
    @GetMapping("/stacks")
    public ResponseEntity<List<String>> getStacks() {
        return ResponseEntity.ok(jobPostingService.getStacks());
    }

    // 빠진 값도 INVALID_JOB_FILTER로 답하도록 required = false로 받아 서비스에서 검사한다
    @Override
    @GetMapping
    public ResponseEntity<JobPostingFileResponse> getPostingFile(@RequestParam(required = false) String category) {
        return ResponseEntity.ok(jobPostingService.getPostingFile(category));
    }
}
