package grep.teum.domain.job.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 직무 파일을 묶는 폴더.
 */
@Getter
@RequiredArgsConstructor
public enum JobGroup {
    DEVELOPMENT("dev"),
    OTHER("etc");

    private final String folderName;
}
