package grep.teum.domain.report.mapper;

import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.community.dto.response.PostImageResponse;
import grep.teum.domain.report.dto.response.ReportResponse;
import grep.teum.domain.report.entity.Report;
import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.enums.SanctionType;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReportMapper {

    @Mapping(target = "reportId", source = "report.id")
    ReportResponse toResponse(
            Report report,
            AuthorResponse author,
            List<PostImageResponse> images,
            List<ReportReason> reasons,
            int reportCount,
            SanctionType nextSanction);
}
