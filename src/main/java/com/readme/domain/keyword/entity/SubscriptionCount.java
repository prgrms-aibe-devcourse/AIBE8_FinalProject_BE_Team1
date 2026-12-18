package com.readme.domain.keyword.entity;

import com.readme.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubscriptionCount extends BaseEntity {

    @Id
    @Column(name = "member_id")
    private Long memberId;

    @Column(nullable = false)
    private int subscribedCount;

    public boolean isFull(int limit) {
        return subscribedCount >= limit;
    }

    public void increaseSubscribedCount() {
        subscribedCount++;
    }
}
