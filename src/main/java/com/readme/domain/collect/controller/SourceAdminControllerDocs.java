package com.readme.domain.collect.controller;

import com.readme.domain.collect.dto.request.SourceCreateRequest;
import com.readme.domain.collect.dto.response.SourceCreateResponse;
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
}
