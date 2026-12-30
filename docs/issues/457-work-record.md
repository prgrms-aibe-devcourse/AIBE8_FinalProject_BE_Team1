# #457 날짜별 야근 기록 저장

- 이슈: #457 · 담당: 현정 · 작성일: 2026-12-31

## 한 줄 요약

로그인한 회원이 날짜마다 실제 출근·퇴근 시각을 저장하고 한 달씩 조회한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/members/me/work-records?month=2026-12` — 한 달 기록 |
| API | `PUT /api/members/me/work-records/{workDate}` — 이미 있으면 새 값으로 바꾼다 |
| API | `DELETE /api/members/me/work-records/{workDate}` — 없어도 204 |
| 테이블 | `work_record` 추가. 회원과 날짜마다 한 줄이다 |
| 탈퇴 정리 | 회원을 정리할 때 근무 기록도 지운다 (`SalaryMemberListener`) |

## 흐름

```
PUT으로 그날의 출근·퇴근 시각을 보낸다
 → 앞으로 올 날짜면 400 WORK_RECORD_FUTURE_DATE_EXCEPTION
 → createOrUpdate()가 한 번의 SQL로 새로 넣거나 바꾼다
```

## 헷갈리기 쉬운 것

- 야근 시간과 금액은 저장하지 않는다. 화면이 실제 시각과 입력한 근무 시간을 비교해서 계산한다.
- `endTime`이 null이면 아직 일하는 중이다.
- 자정을 넘긴 시간은 기록할 수 없다.
