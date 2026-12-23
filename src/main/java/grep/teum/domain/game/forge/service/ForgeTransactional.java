package grep.teum.domain.game.forge.service;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * ForgeProfileService.lockProfile로 시작하는 메서드에 붙이는 트랜잭션.
 *
 * <p>MySQL 기본값(REPEATABLE READ)은 트랜잭션의 첫 조회 때 읽는 시점을 고정한다. 그러면 앞 요청이 끝나기를 기다렸다가
 * 프로필을 잠가도, 무기·도감은 앞 요청이 바꾸기 전 값으로 읽혀 이미 판 무기를 또 파는 일이 생긴다. READ COMMITTED는
 * 조회할 때마다 커밋된 최신 값을 읽는다.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Transactional(isolation = Isolation.READ_COMMITTED)
public @interface ForgeTransactional {}
