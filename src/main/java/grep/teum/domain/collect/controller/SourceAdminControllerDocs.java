package grep.teum.domain.collect.controller;

import grep.teum.domain.collect.dto.request.SourceCreateRequest;
import grep.teum.domain.collect.dto.request.SourceEnabledChangeRequest;
import grep.teum.domain.collect.dto.response.SourceCreateResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface SourceAdminControllerDocs {

    @Operation(
            summary = "출처 등록",
            description = "새 출처를 사용 중 상태로 저장하고 201과 새 출처 id를 준다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION. "
                    + "RSS·Atom 출처는 collectorKey와 dailyLimit을 넣지 않고 API 출처는 등록된 collectorKey를 넣고 summaryMaxLength를 넣지 않는다. "
                    + "빈 칸·길이 초과·틀린 cron·형식에 맞지 않는 칸·등록되지 않은 collectorKey는 400 INVALID_INPUT_EXCEPTION이고 틀린 칸은 errors에 담는다. "
                    + "format과 domain에 없는 값을 넣으면 400 INVALID_JSON_EXCEPTION이고 errors가 없다. "
                    + "이름과 URL은 앞뒤 공백을 지우고 저장하며 이미 등록된 이름은 409 SOURCE_NAME_DUPLICATED_EXCEPTION이고 "
                    + "이미 등록된 URL은 409 SOURCE_URL_DUPLICATED_EXCEPTION. "
                    + "이미 등록된 collectorKey는 409 SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION")
    ResponseEntity<SourceCreateResponse> createSource(SourceCreateRequest request);

    @Operation(
            summary = "출처 사용 여부 변경",
            description = "출처를 켜거나 끄고 204를 준다. 이미 같은 상태여도 204를 준다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION. "
                    + "끈 출처는 다음 수집부터 멈추고 기술 블로그는 회사 목록과 글 조회에서도 빠진다. 저장한 글은 지우지 않는다. "
                    + "enabled가 없으면 400 INVALID_INPUT_EXCEPTION이고 없는 출처는 404 SOURCE_NOT_FOUND_EXCEPTION")
    ResponseEntity<Void> changeEnabled(Long sourceId, SourceEnabledChangeRequest request);
}
