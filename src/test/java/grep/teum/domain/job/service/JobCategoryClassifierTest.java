package grep.teum.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.job.enums.JobCategory;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

// 제목은 Greenhouse에 실제로 올라온 공고에서 가져왔다
class JobCategoryClassifierTest {

    private final JobCategoryClassifier classifier = new JobCategoryClassifier();

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "Software Engineer, Backend - 광고 | BACKEND",
                "[쿠팡페이] Senior Back-end Engineer (계약직) | BACKEND",
                "Staff Software Engineer (소프트웨어 엔지니어) | BACKEND",
                "Software Engineer, Frontend - 로컬 잡스 | FRONTEND",
                "[쿠팡페이] Staff iOS Engineer (Rocket Pay) | MOBILE",
                "Software Engineer, Machine Learning - 검색 (품질) | DATA_AI",
                "Senior Data Analyst (Analytics Team) - Coupang Play | DATA_AI",
                "[Infra Div.] 클라우드·네트워크 보안 대응 엔지니어 (5~8년) | INFRA_SECURITY",
                "Software Engineer, Site Reliability Engineer | INFRA_SECURITY",
                "Product Manager - 광고 (광고 상품) | PRODUCT",
                "Product Designer - 커뮤니티 | DESIGN",
                "Regional Marketing Manager | MARKETING",
                "Enterprise Account Executive - Hunter (New Logo) | SALES",
                "General Affairs Manager (총무) - 경영지원 (피플) | MANAGEMENT",
                "[쿠팡] 공정거래 컴플라이언스 변호사 (8년 이상) | MANAGEMENT"
            })
    void 제목으로_직무를_고른다(String title, JobCategory expected) {
        assertThat(classifier.classify(title, List.of())).contains(expected);
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "Software Engineer, Backend - 피드 (ML Data Platform) | BACKEND",
                "[AI Frontier Div.] Senior Product Designer (10년 이상) | DESIGN",
                "[PUBG Franchise] 한국 배틀그라운드 모바일 마케팅 담당자 | MARKETING",
                "[쿠팡] 구매담당자 (Cloud Procurement) | MANAGEMENT",
                "Staff, Network Engineer (Fulfillment and Logistics Network Engineering) | INFRA_SECURITY"
            })
    void 팀_이름보다_직무_이름을_먼저_본다(String title, JobCategory expected) {
        assertThat(classifier.classify(title, List.of())).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "[쿠팡로지스틱스서비스] 서브허브 물류 자동화 설비보전 엔지니어 모집",
                "[쿠팡] 물류부동산 개발 및 투자 전문가 채용",
                "[쿠팡풀필먼트서비스] 물류센터 보건관리자 (인천51센터)",
                "Hardware - Silicon Validation Engineer (NPU SoC)",
                "Software Engineer, Compiler (Front-end)",
                "[CPLB] 사내 통번역사 (한영 / 계약직)",
                "채용관심등록 Expression of Interest: Software Engineer - Korea"
            })
    void 물류_시설_하드웨어_통번역_인재풀은_부서와_상관없이_고르지_않는다(String title) {
        assertThat(classifier.classify(title, List.of("Finance"))).isEmpty();
    }

    @Test
    void 제목으로_알_수_없으면_부서로_고르고_부서로도_모르면_고르지_않는다() {
        assertThat(classifier.classify("[Coupang] Senior FP&A", List.of("Finance")))
                .contains(JobCategory.MANAGEMENT);
        assertThat(classifier.classify("Operations Manager - 서비스 운영", List.of("Service Operations")))
                .isEmpty();
    }
}
