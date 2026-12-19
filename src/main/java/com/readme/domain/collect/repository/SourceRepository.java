package com.readme.domain.collect.repository;

import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.SourceDomain;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceRepository extends JpaRepository<Source, Long> {

    List<Source> findAllByEnabledTrue();

    boolean existsByUrl(String url);

    boolean existsByName(String name);

    boolean existsByCollectorKey(String collectorKey);

    Optional<Source> findByCollectorKey(String collectorKey);

    Optional<Source> findByName(String name);

    Optional<Source> findByIdAndDomainAndEnabledTrue(Long id, SourceDomain domain);

    List<Source> findAllByDomainAndEnabledTrueOrderByIdAsc(SourceDomain domain);
}
