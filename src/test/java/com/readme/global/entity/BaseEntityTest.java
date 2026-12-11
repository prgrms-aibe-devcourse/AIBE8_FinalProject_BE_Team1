package com.readme.global.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.member.entity.Member;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

// 테스트도 docker-compose의 MySQL을 쓰므로 내장 DB로 바꾸지 않는다
// 테이블은 Flyway SQL에 있는 것만 생기므로 테스트용 엔티티 대신 BaseEntity를 상속한 Member로 확인한다
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BaseEntityTest {

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void 저장하면_생성_시각과_수정_시각이_채워진다() {
        Member saved = entityManager.persistFlushFind(newMember());

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isEqualTo(saved.getCreatedAt());
    }

    @Test
    void 수정하면_수정_시각만_바뀐다() {
        Member saved = entityManager.persistFlushFind(newMember());
        LocalDateTime createdAt = saved.getCreatedAt();
        LocalDateTime updatedAtBeforeChange = saved.getUpdatedAt();

        saved.changePassword("changed-password");
        entityManager.flush();
        entityManager.clear();
        Member changed = entityManager.find(Member.class, saved.getId());

        assertThat(changed.getCreatedAt()).isEqualTo(createdAt);
        assertThat(changed.getUpdatedAt()).isAfterOrEqualTo(updatedAtBeforeChange);
        assertThat(changed.getPassword()).isEqualTo("changed-password");
    }

    private Member newMember() {
        return Member.createByEmail("base-entity@test.com", "password", "기본엔티티", "BASEENT001");
    }
}
