package com.readme.domain.job.repository;

import com.readme.domain.job.entity.JobPosting;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    // 갱신할 때 직군·지역을 비교하므로 함께 가져온다. 공고마다 따로 조회하지 않게 한다
    @EntityGraph(attributePaths = {"categories", "regions"})
    List<JobPosting> findAllBySourceIdAndExternalIdIn(Long sourceId, Collection<String> externalIds);


}
