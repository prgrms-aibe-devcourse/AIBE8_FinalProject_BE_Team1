package grep.teum.domain.job.dto.response;

import grep.teum.domain.job.enums.JobCategory;
import java.util.List;

public record JobCategoryFolderResponse(
        JobCategory category, String name, String folderName, List<JobFileResponse> files) {}
