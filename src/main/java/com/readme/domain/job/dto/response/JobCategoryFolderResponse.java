package com.readme.domain.job.dto.response;

import com.readme.domain.job.entity.JobCategory;
import java.util.List;

public record JobCategoryFolderResponse(
        JobCategory category, String name, String folderName, List<JobFileResponse> files) {}
