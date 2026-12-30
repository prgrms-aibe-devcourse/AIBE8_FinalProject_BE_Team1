package grep.teum.domain.salary.repository;

import grep.teum.domain.salary.entity.WorkRecord;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WorkRecordRepository extends JpaRepository<WorkRecord, Long> {

    List<WorkRecord> findAllByMemberIdAndWorkDateBetweenOrderByWorkDateAsc(
            Long memberId, LocalDate firstDate, LocalDate lastDate);

    // 같은 날짜를 저장하는 요청이 동시에 두 번 와도 unique 키 에러 없이 나중 값이 남는다
    @Modifying(clearAutomatically = true)
    @Query(value = """
            insert into work_record (member_id, work_date, start_time, end_time, unpaid_leave, created_at, updated_at)
            values (:memberId, :workDate, :startTime, :endTime, :unpaidLeave, :now, :now)
            on duplicate key update start_time = :startTime, end_time = :endTime, unpaid_leave = :unpaidLeave, updated_at = :now""", nativeQuery = true)
    void createOrUpdate(
            Long memberId,
            LocalDate workDate,
            LocalTime startTime,
            LocalTime endTime,
            boolean unpaidLeave,
            LocalDateTime now);

    @Modifying
    @Query("delete from WorkRecord r where r.memberId = :memberId and r.workDate = :workDate")
    void deleteByMemberIdAndWorkDate(Long memberId, LocalDate workDate);

    @Modifying
    @Query("delete from WorkRecord r where r.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
