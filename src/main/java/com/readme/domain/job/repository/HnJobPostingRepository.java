package com.readme.domain.job.repository;

import com.readme.domain.job.entity.HnJobPosting;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HnJobPostingRepository extends JpaRepository<HnJobPosting, Long> {

    List<HnJobPosting> findAllByHnIdIn(Collection<Long> hnIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from HnJobPosting p where p.hnId not in :listedHnIds")
    int deleteAllByHnIdNotIn(Collection<Long> listedHnIds);
}
