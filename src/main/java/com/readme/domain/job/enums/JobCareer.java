package com.readme.domain.job.enums;

import com.readme.domain.job.entity.ExperienceLevel;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum JobCareer {
    NEW("신입", Set.of(ExperienceLevel.NEW, ExperienceLevel.ANY)),
    EXPERIENCED("경력", Set.of(ExperienceLevel.EXPERIENCED, ExperienceLevel.ANY));

    private final String label;
    private final Set<ExperienceLevel> levels;
}
