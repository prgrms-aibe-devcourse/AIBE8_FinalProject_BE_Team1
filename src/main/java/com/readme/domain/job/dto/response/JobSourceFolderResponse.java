package com.readme.domain.job.dto.response;

import java.util.List;

public record JobSourceFolderResponse(String folderName, List<JobCategoryFolderResponse> folders) {}
