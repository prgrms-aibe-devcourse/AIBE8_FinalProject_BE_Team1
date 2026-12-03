package com.readme.global.entity;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

// 테스트도 docker-compose의 MySQL을 쓰므로 내장 DB로 바꾸지 않는다
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BaseEntityTest {

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void 저장하면_생성_시각과_수정_시각이_채워진다() {
        SampleEntity saved = entityManager.persistFlushFind(new SampleEntity("처음"));

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isEqualTo(saved.getCreatedAt());
    }

    @Test
    void 수정하면_수정_시각만_바뀐다() {
        SampleEntity saved = entityManager.persistFlushFind(new SampleEntity("처음"));
        LocalDateTime createdAt = saved.getCreatedAt();
        LocalDateTime updatedAtBeforeChange = saved.getUpdatedAt();

        saved.changeName("수정");
        entityManager.flush();
        entityManager.clear();
        SampleEntity changed = entityManager.find(SampleEntity.class, saved.getId());

        assertThat(changed.getCreatedAt()).isEqualTo(createdAt);
        assertThat(changed.getUpdatedAt()).isAfterOrEqualTo(updatedAtBeforeChange);
        assertThat(changed.getName()).isEqualTo("수정");
    }

    @Entity
    static class SampleEntity extends BaseEntity {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long id;

        private String name;

        protected SampleEntity() {}

        SampleEntity(String name) {
            this.name = name;
        }

        Long getId() {
            return id;
        }

        String getName() {
            return name;
        }

        void changeName(String name) {
            this.name = name;
        }
    }
}
