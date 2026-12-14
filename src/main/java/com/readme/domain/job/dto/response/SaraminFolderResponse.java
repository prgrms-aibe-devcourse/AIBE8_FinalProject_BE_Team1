package com.readme.domain.job.dto.response;

import java.util.List;

public record SaraminFolderResponse(String folderName, List<JobCategoryFolderResponse> folders) {}
