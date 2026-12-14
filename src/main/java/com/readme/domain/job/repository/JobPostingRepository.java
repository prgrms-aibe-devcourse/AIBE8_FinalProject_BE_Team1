package com.readme.domain.job.repository;

import com.readme.domain.job.entity.ExperienceLevel;
import com.readme.domain.job.entity.JobCategory;
import com.readme.domain.job.entity.JobPosting;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    // 갱신할 때 직군·지역을 비교하므로 함께 가져온다. 공고마다 따로 조회하지 않게 한다
    @EntityGraph(attributePaths = {"categories", "regions"})
    List<JobPosting> findAllBySourceIdAndExternalIdIn(Long sourceId, Collection<String> externalIds);

    // 컬렉션 fetch와 개수 제한을 한 쿼리에 쓰면 Hibernate가 메모리에서 자르므로, 공고 id만 먼저 골라 자른다
    // 직군이 없는 공고(HN 채용공고)는 직군 조인에서 빠진다
    @Query("""
            select p.id
            from JobPostingCategory c
            join c.jobPosting p
            where c.category = :category
              and p.experienceLevel in :levels
            order by p.deadline asc nulls last, p.id asc
            """)
    List<Long> findIdsByCategoryAndExperienceLevels(
            JobCategory category, Collection<ExperienceLevel> levels, Pageable pageable);

    @EntityGraph(attributePaths = {"regions"})
    List<JobPosting> findAllWithRegionsByIdIn(Collection<Long> ids);
}
