package grep.teum.domain.community.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProfanityCheckerTest {

    private final ProfanityChecker checker = new ProfanityChecker();

    @ParameterizedTest
    @ValueSource(
            strings = {
                "시발 뭐야",
                "아 시발",
                "씨1발",
                "씨@발 진짜",
                "시.발",
                "씨팔",
                "씨바",
                "이런 씹새야",
                "병신아",
                "병신이네",
                "ㅅㅂ 짜증",
                "개새끼",
                "이 새끼가",
                "개색기",
                "존나 웃기네",
                "지랄하네",
                "좆같네",
                "미친놈",
                "느금마",
                "Fuck you",
                "BULLSHIT",
                "첫 줄은 평범하다\n둘째 줄은 시발"
            })
    void 욕설과_변형을_찾는다(String text) {
        assertThat(checker.containsProfanity(text)).as(text).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "내일 다시 발표합니다",
                "메일을 다시발송해 주세요",
                "즉시발송 상품",
                "오늘 날씨발표",
                "역시...발전이 빠르다",
                "10시 발표 예정",
                "7시발 KTX",
                "오전 7시발 KTX",
                "오후7시발 열차",
                "논란의 시발점",
                "시바견 키우는 분",
                "시범 운영을 시작했다",
                "새 신발 샀어요",
                "식빵 추천 좀",
                "심판 판정 논란",
                "아저씨바지",
                "껌을 씹었다",
                "말을 곱씹는 중",
                "병신년은 2016년",
                "질병신고 방법",
                "변신 로봇",
                "새끼 고양이 분양",
                "새끼손가락을 다쳤다",
                "강아지가 새끼를 낳았다",
                "무지개색기본 테마",
                "21세기 최고의 발명",
                "그 영화 아직 보지 마세요",
                "잠을 자지 못했어요",
                "전염병 관련 뉴스",
                "한남동 맛집",
                "불이 꺼져 있어요",
                "너무 졸린 오후",
                "시스템 관리자에게 문의하세요",
                "GeekNews system design 글",
                "bitcoin 가격"
            })
    void 평범한_문장은_통과한다(String text) {
        assertThat(checker.containsProfanity(text)).as(text).isFalse();
    }
}
