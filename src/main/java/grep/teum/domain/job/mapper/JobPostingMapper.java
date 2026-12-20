package grep.teum.domain.job.mapper;

import grep.teum.domain.job.dto.response.JobPostingResponse;
import grep.teum.domain.job.entity.JobPosting;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface JobPostingMapper {

    @Mapping(target = "company", source = "companyName")
    @Mapping(target = "link", source = "url")
    JobPostingResponse toResponse(JobPosting jobPosting);
}
