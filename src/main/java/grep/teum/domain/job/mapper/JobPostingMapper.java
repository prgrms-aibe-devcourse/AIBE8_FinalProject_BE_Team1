package grep.teum.domain.job.mapper;

import grep.teum.domain.job.dto.response.JobPostingResponse;
import grep.teum.domain.job.entity.JobPosting;
import grep.teum.domain.job.enums.JobStack;
import java.util.List;
import java.util.Set;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface JobPostingMapper {

    @Mapping(target = "company", source = "companyName")
    @Mapping(target = "link", source = "url")
    @Mapping(target = "stacks", source = "stackValues")
    JobPostingResponse toResponse(JobPosting jobPosting);

    // enum 선언 순서로 준다
    default List<String> toStackLabels(Set<JobStack> stacks) {
        return stacks.stream().sorted().map(JobStack::getLabel).toList();
    }
}
