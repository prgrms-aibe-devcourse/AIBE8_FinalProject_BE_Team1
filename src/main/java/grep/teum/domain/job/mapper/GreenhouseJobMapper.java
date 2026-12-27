package grep.teum.domain.job.mapper;

import grep.teum.domain.job.dto.CollectedJobPosting;
import grep.teum.domain.job.dto.GreenhouseJobListResponse.Department;
import grep.teum.domain.job.dto.GreenhouseJobListResponse.Job;
import grep.teum.domain.job.enums.ExperienceLevel;
import grep.teum.domain.job.enums.JobCategory;
import grep.teum.domain.job.enums.JobGroup;
import grep.teum.domain.job.enums.JobRegion;
import grep.teum.domain.job.enums.JobStack;
import grep.teum.domain.job.service.JobCategoryClassifier;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Greenhouse 공고 하나를 저장할 모양으로 바꾼다. 경력과 마감일은 값이 없어 무관과 상시채용으로 둔다.
 */
@Component
@RequiredArgsConstructor
public class GreenhouseJobMapper {

    // job_posting 칸 길이
    private static final int TITLE_MAX_LENGTH = 255;
    private static final int URL_MAX_LENGTH = 500;

    private static final Pattern LOCATION_SEPARATOR = Pattern.compile("[;/]");
    private static final Pattern KOREA = Pattern.compile("korea|한국|대한민국", Pattern.CASE_INSENSITIVE);
    private static final Pattern REMOTE = Pattern.compile("remote|원격", Pattern.CASE_INSENSITIVE);
    private static final Map<JobRegion, Pattern> CITIES = cities();

    private final JobCategoryClassifier jobCategoryClassifier;

    public boolean isInKorea(Job job) {
        return !toRegions(job).isEmpty();
    }

    /**
     * 직무를 알 수 없거나, 꼭 필요한 값이 없거나, 저장할 수 있는 길이를 넘는 공고는 빈 값을 돌려준다.
     */
    public Optional<CollectedJobPosting> toCollected(String companyName, Job job) {
        if (job.id() == null || !fits(job.title(), TITLE_MAX_LENGTH) || !isLink(job.absoluteUrl())) {
            return Optional.empty();
        }
        return jobCategoryClassifier
                .classify(job.title(), departmentNames(job))
                .map(category -> new CollectedJobPosting(
                        String.valueOf(job.id()),
                        companyName,
                        job.title().strip(),
                        ExperienceLevel.ANY,
                        null,
                        job.absoluteUrl(),
                        Set.of(category),
                        toRegions(job),
                        toStacks(category, job.content())));
    }

    private static boolean fits(String value, int maxLength) {
        return StringUtils.hasText(value) && value.length() <= maxLength;
    }

    private static boolean isLink(String url) {
        return fits(url, URL_MAX_LENGTH) && (url.startsWith("https://") || url.startsWith("http://"));
    }

    private static List<String> departmentNames(Job job) {
        return job.departments() == null
                ? List.of()
                : job.departments().stream()
                        .map(Department::name)
                        .filter(StringUtils::hasText)
                        .toList();
    }

    // 영업 공고에도 AWS 같은 말이 나오므로 개발 직무에서만 찾는다. 본문은 이스케이프한 HTML이라 두 번 푼다
    private static Set<JobStack> toStacks(JobCategory category, String content) {
        if (category.getGroup() != JobGroup.DEVELOPMENT || content == null) {
            return Set.of();
        }
        String html = Jsoup.parse(content).text();
        return JobStack.findAllIn(Jsoup.parse(html).text());
    }

    // "Seoul, South Korea; Tokyo, Japan"처럼 여러 곳이 이어져 온다. 한국 근무지가 없으면 빈 집합이다
    private static Set<JobRegion> toRegions(Job job) {
        Set<JobRegion> regions = EnumSet.noneOf(JobRegion.class);
        if (job.location() == null || job.location().name() == null) {
            return regions;
        }
        for (String place : LOCATION_SEPARATOR.split(job.location().name())) {
            toRegion(place).ifPresent(regions::add);
        }
        return regions;
    }

    private static Optional<JobRegion> toRegion(String place) {
        Optional<JobRegion> city = CITIES.entrySet().stream()
                .filter(entry -> entry.getValue().matcher(place).find())
                .map(Map.Entry::getKey)
                .findFirst();
        if (city.isPresent() || !KOREA.matcher(place).find()) {
            return city;
        }
        return Optional.of(REMOTE.matcher(place).find() ? JobRegion.REMOTE : JobRegion.ETC);
    }

    private static Map<JobRegion, Pattern> cities() {
        Map<JobRegion, String> regexes = new LinkedHashMap<>();
        regexes.put(JobRegion.SEOUL, "seoul|서울");
        regexes.put(JobRegion.GYEONGGI, "gyeonggi|경기|pangyo|판교|seongnam|성남|bundang|분당|suwon|수원|hwaseong|화성|dongtan|동탄");
        regexes.put(JobRegion.INCHEON, "incheon|인천");
        regexes.put(JobRegion.BUSAN, "busan|부산");
        regexes.put(JobRegion.DAEJEON, "daejeon|대전");
        Map<JobRegion, Pattern> cities = new LinkedHashMap<>();
        regexes.forEach((region, regex) -> cities.put(region, Pattern.compile(regex, Pattern.CASE_INSENSITIVE)));
        return cities;
    }
}
