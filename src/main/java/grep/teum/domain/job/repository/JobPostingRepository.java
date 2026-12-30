package grep.teum.domain.job.repository;

import grep.teum.domain.job.entity.JobPosting;
import grep.teum.domain.job.enums.JobCategory;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {

    // 갱신할 때 직무·지역·기술스택을 비교하므로 함께 가져온다. 공고마다 따로 조회하지 않게 한다
    @EntityGraph(attributePaths = {"categories", "regions", "stacks"})
    List<JobPosting> findAllBySourceIdAndExternalIdIn(Long sourceId, Collection<String> externalIds);

    // 컬렉션 fetch와 개수 제한을 한 쿼리에 쓰면 Hibernate가 메모리에서 자르므로, 공고 id만 먼저 골라 자른다
    // 직무가 없는 공고는 직무 조인에서 빠진다. 마감일이 같거나 모두 상시채용이면 나중에 저장한 공고가 먼저 온다
    // 마감 지난 공고는 오전 10시 정리 전까지 DB에 남아 있고 마감일 순의 맨 앞에 오므로 여기서 뺀다
    @Query("""
            select p.id
            from JobPostingCategory c
            join c.jobPosting p
            where c.category = :category
              and (p.deadline is null or p.deadline >= :now)
            order by p.deadline asc nulls last, p.id desc
            """)
    List<Long> findIdsByCategory(JobCategory category, LocalDateTime now, Pageable pageable);

    @EntityGraph(attributePaths = {"regions", "stacks"})
    List<JobPosting> findAllWithRegionsAndStacksByIdIn(Collection<Long> ids);

    // 벌크 DELETE에는 cascade가 걸리지 않는다. FK가 걸린 직무·지역·기술스택을 먼저 지운다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from JobPostingCategory c
            where c.jobPosting.id in (select p.id from JobPosting p where p.deadline < :cutoff)
            """)
    int deleteCategoriesByDeadlineBefore(LocalDateTime cutoff);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from JobPostingRegion c
            where c.jobPosting.id in (select p.id from JobPosting p where p.deadline < :cutoff)
            """)
    int deleteRegionsByDeadlineBefore(LocalDateTime cutoff);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from JobPostingStack c
            where c.jobPosting.id in (select p.id from JobPosting p where p.deadline < :cutoff)
            """)
    int deleteStacksByDeadlineBefore(LocalDateTime cutoff);

    // 상시채용은 deadline이 NULL이라 비교에서 빠진다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from JobPosting p where p.deadline < :cutoff")
    int deleteAllByDeadlineBefore(LocalDateTime cutoff);

    // 지울 때 cascade가 공고마다 조회하지 않도록 함께 가져온다
    @EntityGraph(attributePaths = {"categories", "regions", "stacks"})
    @Query("select p from JobPosting p where p.sourceId = :sourceId and p.externalId not in :externalIds")
    List<JobPosting> findAllMissing(Long sourceId, Collection<String> externalIds);
}
