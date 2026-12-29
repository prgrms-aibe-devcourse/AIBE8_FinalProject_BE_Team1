package grep.teum.domain.job.dto.response;

import java.util.List;

public record JobFolderResponse(String folderName, List<JobFileResponse> files) {}
