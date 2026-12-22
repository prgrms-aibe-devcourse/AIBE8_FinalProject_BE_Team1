package grep.teum.domain.game.forge.enums;

import grep.teum.domain.game.forge.service.ForgeRule;
import java.util.Arrays;
import java.util.List;
import lombok.Getter;

/**
 * 무기 18종 (검·도끼·지팡이 각 5종 + 종류별 에픽 1종).
 *
 * <p>tierNames는 5단계마다 바뀌는 이름이다. [+1~5, +6~10, +11~15, +16~20]
 * 무기 그림은 프론트가 같은 code로 그린다.
 */
@Getter
public enum WeaponKind {
    // 검
    WANDERER(
            WeaponType.SWORD,
            false,
            "먼 길을 함께 걸어 온 평범한 강철 검. 평범해서 오래 남았다.",
            "녹슨 여행자의 검",
            "여행자의 장검",
            "먼 길의 동반자",
            "귀향하는 용사의 검"),
    MOONLIGHT(WeaponType.SWORD, false, "달빛 아래에서만 칼날이 보인다는 가느다란 레이피어.", "달빛 연습검", "은월 레이피어", "초승달의 찌르기", "만월의 맹세"),
    ELVEN(
            WeaponType.SWORD,
            false,
            "엘프 순찰대가 숲길에서 쓰던 곡도. 천 년이 지나도 녹슬지 않는다.",
            "숲길의 곡도",
            "엘프 순찰대의 곡도",
            "고목의 노래",
            "천년 숲의 곡도"),
    KNIGHT(
            WeaponType.SWORD,
            false,
            "북쪽 성벽을 지키던 기사단의 대검. 무겁지만 흔들리지 않는다.",
            "수련 기사의 대검",
            "북방 기사단 대검",
            "성벽을 지킨 대검",
            "불멸 기사단장의 대검"),
    AZURE(WeaponType.SWORD, false, "호수의 물결을 본떠 벼린 검. 휘두르면 물소리가 난다.", "물결 무늬 검", "청람의 물결검", "호수를 가르는 검", "심해의 파도검"),

    // 도끼
    WOODCUTTER(
            WeaponType.AXE,
            false,
            "숲지기 마을의 손도끼. 장작을 패던 날이 전투보다 길었다.",
            "나무꾼의 손도끼",
            "숲지기의 도끼",
            "늙은 참나무의 도끼",
            "세계수를 다듬는 도끼"),
    DWARF(
            WeaponType.AXE,
            false,
            "드워프 전사가 대대로 물려 쓰는 전투도끼. 방패보다 단단하다.",
            "견습 전사의 도끼",
            "드워프 전투도끼",
            "산맥 수호자의 도끼",
            "강철 산맥의 왕도끼"),
    NORTHERN(
            WeaponType.AXE,
            false,
            "눈보라 속 북부 전사들의 양날도끼. 한쪽 날은 늘 동료를 향하지 않는다.",
            "눈길 양날도끼",
            "북부 전사의 양날도끼",
            "설원 늑대의 송곳니",
            "영원한 겨울의 양날도끼"),
    HALBERD(
            WeaponType.AXE,
            false,
            "왕도의 성문을 지키던 창도끼. 문이 닫히는 소리를 기억한다.",
            "초병의 할버드",
            "성문 수비대 할버드",
            "왕도의 창도끼",
            "마지막 성문의 할버드"),
    CRESCENT(WeaponType.AXE, false, "초승달처럼 휜 큰 도끼. 밤이 깊을수록 날이 밝아진다.", "초승달 도끼", "달그림자 도끼", "월식의 도끼", "밤을 베는 대월부"),

    // 지팡이
    APPRENTICE(
            WeaponType.STAFF,
            false,
            "모든 마법사가 처음 손에 쥐는 떡갈나무 지팡이.",
            "떡갈나무 지팡이",
            "견습 마법사의 지팡이",
            "일급 마법사의 지팡이",
            "대마법사의 첫 지팡이"),
    FLOWER(
            WeaponType.STAFF,
            false,
            "꽃밭을 피우는 마법만 담긴 지팡이. 쓸모없다는 말을 천 년째 듣는다.",
            "들꽃 지팡이",
            "꽃밭을 피우는 지팡이",
            "봄을 부르는 지팡이",
            "끝없는 화원의 지팡이"),
    PRIEST(
            WeaponType.STAFF,
            false,
            "흔들면 은방울 소리가 나는 사제의 지팡이. 술 냄새가 조금 난다.",
            "수련 사제의 지팡이",
            "은방울 지팡이",
            "축복의 종소리",
            "여신의 은방울"),
    ANCIENT(
            WeaponType.STAFF,
            false,
            "잊힌 마도서를 여는 열쇠였다는 고대의 지팡이.",
            "오래된 마도 지팡이",
            "고대 마도의 지팡이",
            "잊힌 마도서의 열쇠",
            "천년 마도의 정수"),
    STARGAZER(WeaponType.STAFF, false, "별자리를 읽어 길을 찾던 여행자의 지팡이.", "별자리 지팡이", "별읽기의 지팡이", "유성을 부르는 지팡이", "은하를 엮는 지팡이"),

    // 에픽 (낮은 확률로 만들어지거나, +20 무기를 각성하면 얻는다)
    PROMISE(WeaponType.SWORD, true, "다시 만나자는 약속 하나로 천 년을 버틴 검.", "빛바랜 약속", "기억 속의 약속", "용사가 남긴 약속", "천년 약속의 검"),
    BULWARK(
            WeaponType.AXE,
            true,
            "동료의 등 뒤를 한 번도 비우지 않은 전사의 맹세가 깃든 도끼.",
            "대지의 맹세",
            "산을 짊어진 맹세",
            "무너지지 않는 맹세",
            "대지 그 자체"),
    EVERBLOOM(
            WeaponType.STAFF,
            true,
            "세상에서 가장 쓸모없고 가장 아름다운 마법으로 만든 지팡이.",
            "피어난 꽃 지팡이",
            "시들지 않는 꽃",
            "영원히 피는 화원",
            "지지 않는 꽃의 지팡이");

    private final WeaponType type;
    private final boolean epic;
    private final String description;
    private final List<String> tierNames;

    WeaponKind(WeaponType type, boolean epic, String description, String... tierNames) {
        this.type = type;
        this.epic = epic;
        this.description = description;
        this.tierNames = List.of(tierNames);
    }

    public String nameAt(int level) {
        return tierNames.get(ForgeRule.tierOf(level));
    }

    public static List<WeaponKind> commons() {
        return Arrays.stream(values()).filter(kind -> !kind.epic).toList();
    }

    public static WeaponKind epicOf(WeaponType type) {
        return Arrays.stream(values())
                .filter(kind -> kind.epic && kind.type == type)
                .findFirst()
                .orElseThrow();
    }
}
