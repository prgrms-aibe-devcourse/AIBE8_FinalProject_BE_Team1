package grep.teum.domain.salary.repository;

import grep.teum.domain.salary.entity.MemberSalary;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MemberSalaryRepository extends JpaRepository<MemberSalary, Long> {

    // 처음 저장하는 요청이 동시에 두 번 와도 기본 키 에러 없이 나중 값이 남는다
    @Modifying(clearAutomatically = true)
    @Query(value = """
            insert into member_salary (member_id, annual_salary, work_start_time, work_end_time, created_at, updated_at)
            values (:memberId, :annualSalary, :workStartTime, :workEndTime, :now, :now)
            on duplicate key update annual_salary = :annualSalary, work_start_time = :workStartTime,
                work_end_time = :workEndTime, updated_at = :now""", nativeQuery = true)
    void createOrUpdate(
            Long memberId, Long annualSalary, LocalTime workStartTime, LocalTime workEndTime, LocalDateTime now);

    @Modifying
    @Query("delete from MemberSalary s where s.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
