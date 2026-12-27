package grep.teum.domain.job.entity;

import grep.teum.domain.job.dto.CollectedJobPosting;
import grep.teum.domain.job.enums.ExperienceLevel;
import grep.teum.domain.job.enums.JobCategory;
import grep.teum.domain.job.enums.JobRegion;
import grep.teum.domain.job.enums.JobStack;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 채용공고. 직무·지역·기술스택은 공고 하나에 여러 개이고, 공고를 지우면 함께 지워진다. (채용공고 정책 POL-JOB-04, POL-JOB-14)
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_job_posting_source_external",
                        columnNames = {"source_id", "external_id"}))
public class JobPosting extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_id", nullable = false, updatable = false)
    private Long sourceId;

    // 출처의 공고 번호. 출처마다 모양이 달라 문자열로 둔다
    @Column(nullable = false, updatable = false, length = 50)
    private String externalId;

    @Column(nullable = false, length = 100)
    private String companyName;

    @Column(nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private ExperienceLevel experienceLevel;

    // NULL이면 상시채용
    private LocalDateTime deadline;

    @Column(nullable = false, length = 500)
    private String url;

    // 마지막으로 출처 응답에 나온 시각
    @Column(nullable = false)
    private LocalDateTime lastSeenAt;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "jobPosting", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<JobPostingCategory> categories = new HashSet<>();

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "jobPosting", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<JobPostingRegion> regions = new HashSet<>();

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "jobPosting", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<JobPostingStack> stacks = new HashSet<>();

    public JobPosting(Long sourceId, CollectedJobPosting posting, LocalDateTime seenAt) {
        this.sourceId = sourceId;
        this.externalId = posting.externalId();
        this.lastSeenAt = seenAt;
        updateContent(posting);
    }

    public Set<JobCategory> getCategoryValues() {
        return categories.stream().map(JobPostingCategory::getCategory).collect(Collectors.toSet());
    }

    public Set<JobRegion> getRegionValues() {
        return regions.stream().map(JobPostingRegion::getRegion).collect(Collectors.toSet());
    }

    public Set<JobStack> getStackValues() {
        return stacks.stream().map(JobPostingStack::getStack).collect(Collectors.toSet());
    }

    public boolean hasSameContent(CollectedJobPosting posting) {
        return companyName.equals(posting.companyName())
                && title.equals(posting.title())
                && experienceLevel == posting.experienceLevel()
                && Objects.equals(deadline, posting.deadline())
                && url.equals(posting.url())
                && getCategoryValues().equals(posting.categories())
                && getRegionValues().equals(posting.regions())
                && getStackValues().equals(posting.stacks());
    }

    public void updateContent(CollectedJobPosting posting) {
        this.companyName = posting.companyName();
        this.title = posting.title();
        this.experienceLevel = posting.experienceLevel();
        this.deadline = posting.deadline();
        this.url = posting.url();
        replaceCategories(posting.categories());
        replaceRegions(posting.regions());
        replaceStacks(posting.stacks());
    }

    public void markSeen(LocalDateTime seenAt) {
        this.lastSeenAt = seenAt;
    }

    // 전부 지우고 다시 넣으면 Hibernate가 INSERT를 DELETE보다 먼저 보내 유니크 제약에 걸린다. 빠진 것만 지우고 새것만 더한다
    private void replaceCategories(Set<JobCategory> newCategories) {
        categories.removeIf(category -> !newCategories.contains(category.getCategory()));
        Set<JobCategory> kept = getCategoryValues();
        newCategories.stream()
                .filter(category -> !kept.contains(category))
                .forEach(category -> categories.add(new JobPostingCategory(this, category)));
    }

    private void replaceRegions(Set<JobRegion> newRegions) {
        regions.removeIf(region -> !newRegions.contains(region.getRegion()));
        Set<JobRegion> kept = getRegionValues();
        newRegions.stream()
                .filter(region -> !kept.contains(region))
                .forEach(region -> regions.add(new JobPostingRegion(this, region)));
    }

    private void replaceStacks(Set<JobStack> newStacks) {
        stacks.removeIf(stack -> !newStacks.contains(stack.getStack()));
        Set<JobStack> kept = getStackValues();
        newStacks.stream()
                .filter(stack -> !kept.contains(stack))
                .forEach(stack -> stacks.add(new JobPostingStack(this, stack)));
    }
}
