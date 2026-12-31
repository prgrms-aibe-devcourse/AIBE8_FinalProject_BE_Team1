package grep.teum.domain.salary.service;

import grep.teum.domain.salary.dto.request.SalaryRequest;
import grep.teum.domain.salary.dto.response.SalaryResponse;
import grep.teum.domain.salary.repository.MemberSalaryRepository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SalaryService {

    private final MemberSalaryRepository memberSalaryRepository;

    public Optional<SalaryResponse> getMySalary(Long memberId) {
        return memberSalaryRepository.findById(memberId).map(SalaryResponse::from);
    }

    @Transactional
    public void saveMySalary(Long memberId, SalaryRequest request) {
        memberSalaryRepository.createOrUpdate(
                memberId,
                request.getAnnualSalary(),
                request.getWorkStartTime(),
                request.getWorkEndTime(),
                LocalDateTime.now());
    }

    @Transactional
    public void deleteMySalary(Long memberId) {
        memberSalaryRepository.deleteById(memberId);
    }

    @Transactional
    public void deleteSalariesByMemberIds(Collection<Long> memberIds) {
        memberSalaryRepository.deleteAllByMemberIdIn(memberIds);
    }
}
