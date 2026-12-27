package grep.teum.domain.job.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 직무 파일을 묶는 폴더.
 */
@Getter
@RequiredArgsConstructor
public enum JobGroup {
    DEVELOPMENT("개발"),
    OTHER("그 외");

    private final String folderName;
}
