package grep.teum.domain.chat.repository;

import grep.teum.domain.chat.entity.ChatNickname;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ChatNicknameRepository extends JpaRepository<ChatNickname, Long> {

    boolean existsByMemberIdAndNicknameDate(Long memberId, LocalDate nicknameDate);

    Optional<ChatNickname> findByMemberIdAndNicknameDate(Long memberId, LocalDate nicknameDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from ChatNickname n where n.memberId = :memberId and n.nicknameDate = :nicknameDate")
    Optional<ChatNickname> findByMemberIdAndNicknameDateForUpdate(Long memberId, LocalDate nicknameDate);
}
