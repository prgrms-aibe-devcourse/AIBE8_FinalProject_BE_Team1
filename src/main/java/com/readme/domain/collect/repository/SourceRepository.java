package com.readme.domain.collect.repository;

import com.readme.domain.collect.entity.Source;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceRepository extends JpaRepository<Source, Long> {

    List<Source> findAllByEnabledTrue();

    boolean existsByUrl(String url);

    boolean existsByCollectorKey(String collectorKey);
}
