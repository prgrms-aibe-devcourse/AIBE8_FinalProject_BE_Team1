package grep.teum.domain.job.dto.response;

import java.time.LocalDate;
import java.util.List;

// 상세 화면이 없어 공고를 누르면 link(원문)를 새 탭으로 연다. deadline이 null이면 상시채용이고, 기술스택이 없으면 stacks는 빈 목록이다
public record JobPostingResponse(
        Long id, String company, String title, LocalDate deadline, String link, List<String> stacks) {}
