package grep.teum.domain.salary.service;

import grep.teum.domain.salary.dto.request.WorkRecordRequest;
import grep.teum.domain.salary.dto.response.WorkRecordResponse;
import grep.teum.domain.salary.repository.WorkRecordRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkRecordService {

    private final WorkRecordRepository workRecordRepository;

    public List<WorkRecordResponse> getMyRecords(Long memberId, YearMonth month) {
        return workRecordRepository
                .findAllByMemberIdAndWorkDateBetweenOrderByWorkDateAsc(memberId, month.atDay(1), month.atEndOfMonth())
                .stream()
                .map(WorkRecordResponse::from)
                .toList();
    }

    @Transactional
    public void saveMyRecord(Long memberId, LocalDate workDate, WorkRecordRequest request) {
        if (workDate.isAfter(LocalDate.now())) {
            throw new BusinessException(ErrorCode.WORK_RECORD_FUTURE_DATE_EXCEPTION);
        }
        workRecordRepository.createOrUpdate(
                memberId,
                workDate,
                request.getStartTime(),
                request.getEndTime(),
                request.isUnpaidLeave(),
                LocalDateTime.now());
    }

    @Transactional
    public void deleteMyRecord(Long memberId, LocalDate workDate) {
        workRecordRepository.deleteByMemberIdAndWorkDate(memberId, workDate);
    }

    @Transactional
    public void deleteRecordsByMemberIds(Collection<Long> memberIds) {
        workRecordRepository.deleteAllByMemberIdIn(memberIds);
    }
}
