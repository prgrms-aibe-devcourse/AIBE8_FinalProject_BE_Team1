package grep.teum.domain.community.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
                "F1U2C3K",
                "운동!씨발",
                "운동!시발",
                "푸시발",
                "동시발",
                "개시발",
                "늑시발",
                "너시발",
                "한다씨발",
                "한다시발",
                "1씨발",
                "1시발놈",
                "씨발표정",
                "씨발생각",
                "시발표정",
                "야 시발전화 좀 받아",
                "시발지랄",
                "시이발",
                "씨이이발",
                "개시이발",
                "존 나 웃겨",
                "미친 놈",
                "미친 년아",
                "시 발",
                "야 시 발 뭐해",
                "씨 발ㅋㅋ",
                "시 발놈아",
                "시. 발",
                "병 신아",
                "이 새 끼야",
                "지 랄하네",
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
                "푸시발신 설정",
                "알람 동시발동",
                "다시발걸음을 옮겼다",
                "솜씨발휘",
                "시발역에서 출발",
                "시발지와 종착지",
                "서비스를 개시발표했다",
                "역시발전이 빠르다",
                "당시발생한 사고",
                "오후 3시이발 예약",
                "아저씨이발소",
                "오존 나쁨",
                "존 나이트",
                "영향을 미친 년도",
                "오전 10 시 발 KTX",
                "몇 시 발 열차예요",
                "세 시 발 버스",
                "개시 발표",
                "택시 발견",
                "아저씨 발이 크다",
                "날씨 발표",
                "병 신고 접수",
                "새 끼니를 챙기다",
                "하루 세 끼",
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

    @ParameterizedTest
    @CsvSource({
        "야 씨발 뭐해, 야 ** 뭐해",
        "야 씨1발 뭐해, 야 *** 뭐해",
        "씨@#발!, ****!",
        "야 시 발 뭐해, 야 *** 뭐해",
        "운동!씨발, 운동!**",
        "씨😀발 😀, *** 😀",
        "시발 병신아 시발, ** **아 **",
        "What the FUCK, What the ****",
        "a.b.c 씨1발 1.2.3, a.b.c *** 1.2.3",
        "İ 씨발, İ **",
        "오늘 뭐해, 오늘 뭐해",
        "동시발동 v1.2, 동시발동 v1.2"
    })
    void 욕설만_글자_수만큼_별표로_바꾼다(String text, String expected) {
        assertThat(checker.maskProfanity(text)).isEqualTo(expected);
    }

    @Test
    void 빈_문장은_그대로_돌려준다() {
        assertThat(checker.maskProfanity("")).isEmpty();
    }
}
