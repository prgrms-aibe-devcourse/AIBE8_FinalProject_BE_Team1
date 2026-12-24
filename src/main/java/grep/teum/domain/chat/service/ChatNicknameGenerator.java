package grep.teum.domain.chat.service;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
public class ChatNicknameGenerator {

    private static final List<String> ADJECTIVES = List.of(
            "배고픈", "졸린", "신나는", "느긋한", "용감한", "수줍은", "엉뚱한", "부지런한", "게으른", "똑똑한", "행복한", "심심한", "당당한", "조용한", "시끄러운",
            "다정한", "까칠한", "재빠른", "느린", "따뜻한", "차가운", "반짝이는", "수상한", "진지한", "유쾌한", "소심한", "대담한", "꼼꼼한", "덜렁대는", "침착한",
            "성실한", "친절한", "외로운", "궁금한", "화려한", "소박한", "튼튼한", "말랑한", "단단한", "고요한", "쓸쓸한", "억울한", "뿌듯한", "설레는", "그리운",
            "배부른", "목마른", "피곤한", "나른한", "어리둥절한");

    private static final List<String> DEVELOPER_WORDS = List.of(
            "자바", "스프링", "파이썬", "코틀린", "리액트", "도커", "깃허브", "리눅스", "레디스", "카프카", "컴파일러", "디버거", "터미널", "서버", "쿼리", "인덱스",
            "트랜잭션", "스레드", "프로세스", "캐시", "알고리즘", "재귀", "포인터", "배열", "스택", "해시맵", "변수", "상수", "함수", "클래스", "인터페이스", "예외",
            "로그", "배포", "커밋", "브랜치", "패킷", "세션", "쿠키", "토큰", "방화벽", "프록시", "모니터", "키보드", "버그", "패치", "라이브러리", "프레임워크",
            "스케줄러", "람다");

    public String generate() {
        return pick(ADJECTIVES) + " " + pick(DEVELOPER_WORDS);
    }

    private String pick(List<String> words) {
        return words.get(ThreadLocalRandom.current().nextInt(words.size()));
    }
}
