package grep.teum.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * 서비스에서 던지는 모든 에러의 상태 코드와 메시지.
 *
 * <p>사용 규칙
 * <ol>
 *   <li>자기 도메인 구역 안에만 추가한다. 구역이 떨어져 있어서 Git 충돌이 나지 않는다.
 *   <li>추가하기 전에 같은 뜻의 상수가 있는지 먼저 찾는다. (예: MEMBER_NOT_FOUND_EXCEPTION은 모든 도메인에서 재사용)
 *   <li>던질 때는 {@code throw new BusinessException(ErrorCode.XXX_EXCEPTION);} 한 줄이면 된다.
 * </ol>
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    // 공통 (팀장)
    INVALID_INPUT_EXCEPTION(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    INVALID_JSON_EXCEPTION(HttpStatus.BAD_REQUEST, "요청 본문을 읽을 수 없습니다. JSON 형식을 확인해 주세요."),
    INVALID_TYPE_EXCEPTION(HttpStatus.BAD_REQUEST, "경로 또는 쿼리 값의 타입이 올바르지 않습니다."),
    UNAUTHORIZED_EXCEPTION(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN_EXCEPTION(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    PATH_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "요청한 경로를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED_EXCEPTION(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다."),
    DATA_CONFLICT_EXCEPTION(HttpStatus.CONFLICT, "다른 데이터와 충돌합니다."),
    FILE_TOO_LARGE_EXCEPTION(HttpStatus.CONTENT_TOO_LARGE, "파일이 너무 큽니다."),
    INTERNAL_SERVER_ERROR_EXCEPTION(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),

    // 회원·친구·신고·커뮤니티·게임 (영서)
    DUPLICATE_EMAIL_EXCEPTION(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    WITHDRAWN_EMAIL_EXCEPTION(HttpStatus.CONFLICT, "탈퇴한 지 2주가 지나지 않은 이메일입니다."),
    DUPLICATE_NICKNAME_EXCEPTION(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
    BANNED_NICKNAME_EXCEPTION(HttpStatus.BAD_REQUEST, "사용할 수 없는 단어가 들어간 닉네임입니다."),
    NICKNAME_CHANGE_TOO_SOON_EXCEPTION(HttpStatus.TOO_MANY_REQUESTS, "닉네임은 일주일에 한 번만 바꿀 수 있습니다."),
    MEMBER_WITHDRAWN_EXCEPTION(HttpStatus.FORBIDDEN, "탈퇴한 계정입니다. 2주 안에는 복구할 수 있습니다."),
    RESTORABLE_MEMBER_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "복구할 수 있는 계정이 없습니다."),
    MEMBER_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    LOGIN_FAILED_EXCEPTION(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    PASSWORD_NOT_SET_EXCEPTION(HttpStatus.BAD_REQUEST, "구글로 가입한 계정은 비밀번호가 없습니다."),
    PASSWORD_MISMATCH_EXCEPTION(HttpStatus.UNAUTHORIZED, "비밀번호가 올바르지 않습니다."),
    LOGIN_LOCKED_EXCEPTION(HttpStatus.LOCKED, "로그인을 여러 번 실패해 잠시 잠겼습니다. 잠시 후 다시 시도해 주세요."),
    INVALID_REFRESH_TOKEN_EXCEPTION(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요."),
    GOOGLE_EMAIL_ALREADY_REGISTERED_EXCEPTION(HttpStatus.CONFLICT, "이미 이메일로 가입된 주소입니다. 이메일로 로그인해 주세요."),
    GOOGLE_LOGIN_FAILED_EXCEPTION(HttpStatus.UNAUTHORIZED, "구글 로그인에 실패했습니다."),
    SELF_BLOCK_EXCEPTION(HttpStatus.BAD_REQUEST, "나 자신은 차단할 수 없습니다."),
    FRIEND_CODE_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "없는 코드입니다."),
    OWN_FRIEND_CODE_EXCEPTION(HttpStatus.BAD_REQUEST, "본인 코드입니다."),
    ALREADY_FRIEND_EXCEPTION(HttpStatus.CONFLICT, "이미 친구인 회원의 코드입니다."),
    NOT_FRIEND_EXCEPTION(HttpStatus.FORBIDDEN, "친구가 아닌 회원입니다."),
    POST_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "글을 찾을 수 없습니다."),
    COMMENT_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."),
    PROFANITY_EXCEPTION(HttpStatus.BAD_REQUEST, "욕설이 들어 있어 등록할 수 없습니다."),
    INVALID_POST_IMAGE_EXCEPTION(HttpStatus.BAD_REQUEST, "JPG나 PNG 사진만 올릴 수 있습니다."),
    ADULT_POST_IMAGE_EXCEPTION(HttpStatus.BAD_REQUEST, "올릴 수 없는 사진입니다."),
    POST_IMAGE_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "사진을 찾을 수 없습니다. 다시 올려 주세요."),
    POST_IMAGE_LIMIT_EXCEPTION(HttpStatus.TOO_MANY_REQUESTS, "하루에 올릴 수 있는 사진 수를 넘었습니다."),
    POST_IMAGE_UNAVAILABLE_EXCEPTION(HttpStatus.SERVICE_UNAVAILABLE, "지금은 사진을 올릴 수 없습니다. 잠시 후 다시 시도해 주세요."),
    REPORT_NOT_ALLOWED_EXCEPTION(HttpStatus.BAD_REQUEST, "내가 쓴 것과 공지는 신고할 수 없습니다."),
    ALREADY_REPORTED_EXCEPTION(HttpStatus.CONFLICT, "이미 신고했습니다."),
    REPORT_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "신고를 찾을 수 없습니다."),
    REPORT_ALREADY_HANDLED_EXCEPTION(HttpStatus.CONFLICT, "이미 처리한 신고입니다."),
    WRITING_SUSPENDED_EXCEPTION(HttpStatus.FORBIDDEN, "글쓰기가 정지된 동안에는 글과 댓글을 쓸 수 없습니다."),
    OMOK_GAME_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "오목 판을 찾을 수 없습니다."),
    OMOK_NOT_YOUR_TURN_EXCEPTION(HttpStatus.CONFLICT, "상대 차례입니다."),
    OMOK_OUT_OF_BOARD_EXCEPTION(HttpStatus.BAD_REQUEST, "판 밖에는 둘 수 없습니다."),
    OMOK_ALREADY_PLACED_EXCEPTION(HttpStatus.CONFLICT, "이미 돌이 있는 자리입니다."),
    OMOK_NOTHING_TO_UNDO_EXCEPTION(HttpStatus.CONFLICT, "무를 수가 없습니다."),
    OMOK_ALREADY_PLAYING_EXCEPTION(HttpStatus.CONFLICT, "이미 대국 중입니다."),
    OMOK_ALREADY_WAITING_EXCEPTION(HttpStatus.CONFLICT, "이미 대기열에서 대기 중입니다."),
    OMOK_ALREADY_INVITED_EXCEPTION(HttpStatus.CONFLICT, "이미 보낸 초대가 있습니다."),
    OMOK_INVITE_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "이미 사라진 초대입니다."),
    OMOK_FRIEND_PLAYING_EXCEPTION(HttpStatus.CONFLICT, "친구가 대국 중입니다."),
    OMOK_FRIEND_OFFLINE_EXCEPTION(HttpStatus.CONFLICT, "친구가 접속해 있지 않습니다."),
    OMOK_NOT_PLAYER_EXCEPTION(HttpStatus.FORBIDDEN, "게임에 참여하지 않은 플레이어입니다."),
    OMOK_NOT_PLAYING_EXCEPTION(HttpStatus.CONFLICT, "대국 중이 아닙니다."),
    OMOK_UNDO_ALREADY_REQUESTED_EXCEPTION(HttpStatus.CONFLICT, "이미 무르기를 요청했습니다."),
    OMOK_UNDO_NOT_REQUESTED_EXCEPTION(HttpStatus.CONFLICT, "받은 무르기 요청이 없습니다."),
    FORGE_ALREADY_ATTENDED_EXCEPTION(HttpStatus.CONFLICT, "오늘은 이미 출석했습니다."),
    FORGE_NOT_ENOUGH_GOLD_EXCEPTION(HttpStatus.CONFLICT, "골드가 모자랍니다."),
    FORGE_WEAPON_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "무기를 찾을 수 없습니다."),
    FORGE_WEAPON_LIMIT_EXCEPTION(HttpStatus.CONFLICT, "무기고가 가득 찼습니다. 무기를 팔고 다시 시도해 주세요."),
    FORGE_WEAPON_MAX_LEVEL_EXCEPTION(HttpStatus.CONFLICT, "이미 최고 단계인 무기입니다."),
    FORGE_WEAPON_NOT_AWAKENABLE_EXCEPTION(HttpStatus.CONFLICT, "+20 일반·희귀·에픽·레전더리 무기만 각성할 수 있습니다."),
    FORGE_WEAPON_LOCKED_EXCEPTION(HttpStatus.CONFLICT, "잠근 무기는 팔 수 없습니다. 잠금을 풀고 다시 시도해 주세요."),
    FORGE_DUEL_LIMIT_EXCEPTION(HttpStatus.CONFLICT, "오늘 결투 횟수를 다 썼습니다. 내일 다시 겨뤄 주세요."),
    FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION(HttpStatus.CONFLICT, "대표 무기가 없습니다. 무기고에서 대표 무기를 정해 주세요."),
    FORGE_OPPONENT_NO_WEAPON_EXCEPTION(HttpStatus.CONFLICT, "상대에게 대표 무기가 없어 겨룰 수 없습니다."),
    ARCADE_SCORE_OUT_OF_RANGE_EXCEPTION(HttpStatus.BAD_REQUEST, "그 게임에서 낼 수 없는 점수입니다."),

    // 공통 수집·수집 기록·기술 블로그 (현정)
    API_COLLECTOR_NOT_FOUND_EXCEPTION(HttpStatus.INTERNAL_SERVER_ERROR, "출처에 맞는 API 수집기를 찾을 수 없습니다."),
    COLLECT_LOCKED_EXCEPTION(HttpStatus.CONFLICT, "이미 수집 중인 출처입니다."),
    COLLECT_INTERRUPTED_EXCEPTION(HttpStatus.INTERNAL_SERVER_ERROR, "서버가 종료되어 수집이 중단되었습니다."),
    FEED_READ_FAILED_EXCEPTION(HttpStatus.BAD_GATEWAY, "피드를 읽지 못했습니다."),
    SOURCE_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "출처를 찾을 수 없습니다."),
    SOURCE_DISABLED_EXCEPTION(HttpStatus.BAD_REQUEST, "꺼진 출처는 수집할 수 없습니다."),
    SOURCE_URL_DUPLICATED_EXCEPTION(HttpStatus.CONFLICT, "이미 등록된 출처 URL입니다."),
    SOURCE_NAME_DUPLICATED_EXCEPTION(HttpStatus.CONFLICT, "이미 등록된 출처 이름입니다."),
    SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION(HttpStatus.CONFLICT, "이미 등록된 수집기 키입니다."),
    SOURCE_SLUG_DUPLICATED_EXCEPTION(HttpStatus.CONFLICT, "이미 등록된 slug입니다."),
    ARTICLE_INVALID_CURSOR_EXCEPTION(HttpStatus.BAD_REQUEST, "커서를 해석할 수 없습니다."),
    TECH_BLOG_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "기술 블로그를 찾을 수 없습니다."),

    // 채팅 (현정)
    CHAT_MESSAGE_TOO_FREQUENT_EXCEPTION(HttpStatus.TOO_MANY_REQUESTS, "잠시 후 다시 보내 주세요."),
    CHAT_MESSAGE_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "메시지를 찾을 수 없습니다."),
    CHAT_SUSPENDED_EXCEPTION(HttpStatus.FORBIDDEN, "채팅이 금지된 동안에는 메시지를 보낼 수 없습니다."),
    CHAT_ROOM_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "대화방을 찾을 수 없습니다."),

    // 월급 현황 (현정)
    WORK_RECORD_FUTURE_DATE_EXCEPTION(HttpStatus.BAD_REQUEST, "앞으로 올 날짜는 기록할 수 없습니다."),

    // 뉴스·키워드 (태민)
    KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION(HttpStatus.BAD_REQUEST, "키워드 카테고리에 기타(ETC)는 쓸 수 없습니다."),
    KEYWORD_TERM_DUPLICATED_EXCEPTION(HttpStatus.INTERNAL_SERVER_ERROR, "단어나 별칭 하나가 키워드 두 개를 가리킵니다."),
    KEYWORD_LENGTH_INVALID_EXCEPTION(HttpStatus.BAD_REQUEST, "구독할 단어는 공백을 빼고 2~20자로 입력해 주세요."),
    KEYWORD_LETTER_REQUIRED_EXCEPTION(HttpStatus.BAD_REQUEST, "특수문자나 숫자만으로 된 단어는 구독할 수 없습니다."),
    KEYWORD_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "구독할 수 있는 키워드가 아닙니다."),
    SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION(HttpStatus.CONFLICT, "구독은 10개까지 할 수 있습니다."),
    SUBSCRIPTION_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "구독하지 않은 키워드입니다."),
    NEWS_INVALID_CURSOR_EXCEPTION(HttpStatus.BAD_REQUEST, "커서를 해석할 수 없습니다."),
    NEWSDATA_UNAUTHORIZED_EXCEPTION(HttpStatus.BAD_GATEWAY, "NewsData.io API 키가 없거나 올바르지 않습니다."),
    NEWSDATA_FORBIDDEN_EXCEPTION(HttpStatus.BAD_GATEWAY, "NewsData.io 플랜에서 쓸 수 없는 요청입니다."),
    NEWSDATA_INVALID_REQUEST_EXCEPTION(HttpStatus.BAD_GATEWAY, "NewsData.io가 요청 파라미터를 받아들이지 않았습니다."),
    NEWSDATA_RATE_LIMITED_EXCEPTION(HttpStatus.BAD_GATEWAY, "NewsData.io 호출 한도를 넘었습니다."),
    NEWSDATA_WAIT_INTERRUPTED_EXCEPTION(HttpStatus.INTERNAL_SERVER_ERROR, "NewsData.io 호출 한도가 풀리기를 기다리다 중단됐습니다."),
    NEWSDATA_UNAVAILABLE_EXCEPTION(HttpStatus.BAD_GATEWAY, "NewsData.io가 응답하지 않거나 서버 오류를 돌려줬습니다."),
    NEWSDATA_TITLE_KEYWORDS_TOO_LONG_EXCEPTION(HttpStatus.INTERNAL_SERVER_ERROR, "NewsData.io 제목 키워드가 100자를 넘습니다."),
    NEWSDATA_CATEGORY_NOT_CONFIGURED_EXCEPTION(
            HttpStatus.INTERNAL_SERVER_ERROR, "NewsData.io 요청 분류값이나 검색어가 설정되지 않은 카테고리가 있습니다."),
    NEWSDATA_ETC_CATEGORY_CONFIGURED_EXCEPTION(
            HttpStatus.INTERNAL_SERVER_ERROR, "NewsData.io 요청 분류값에 기타(ETC)는 설정할 수 없습니다."),
    NEWS_PUBLISHER_GRADE_DUPLICATED_EXCEPTION(HttpStatus.INTERNAL_SERVER_ERROR, "언론사 등급표에 같은 도메인이 두 등급에 있습니다."),
    NEWSDATA_PUBLISHED_AT_INVALID_EXCEPTION(HttpStatus.BAD_GATEWAY, "NewsData.io 기사의 발행 시각이 UTC 형식이 아닙니다."),
    NEWSDATA_LINK_INVALID_EXCEPTION(HttpStatus.BAD_GATEWAY, "NewsData.io 기사의 링크에서 언론사 도메인을 찾을 수 없습니다."),

    // 테크 피드·채용공고 (지웅)
    HN_API_CALL_FAILED_EXCEPTION(HttpStatus.BAD_GATEWAY, "Hacker News API 호출에 실패했습니다."),
    GREENHOUSE_API_CALL_FAILED_EXCEPTION(HttpStatus.BAD_GATEWAY, "Greenhouse API 호출에 실패했습니다."),
    INVALID_JOB_FILTER(HttpStatus.BAD_REQUEST, "채용공고 직무 값이 올바르지 않습니다."),
    TECH_FEED_INVALID_CURSOR_EXCEPTION(HttpStatus.BAD_REQUEST, "커서를 해석할 수 없습니다."),
    TECH_FEED_SUBSCRIPTION_NOT_FOUND_EXCEPTION(HttpStatus.NOT_FOUND, "구독한 키워드가 아닙니다."),
    ;

    private final HttpStatus status;
    private final String message;
}
