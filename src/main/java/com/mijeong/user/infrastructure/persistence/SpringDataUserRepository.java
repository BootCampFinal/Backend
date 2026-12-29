package com.mijeong.user.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SpringDataUserRepository extends JpaRepository<UserJpaEntity, Long> {

	Optional<UserJpaEntity> findByEmail(String email);

	@Modifying
	@Query("UPDATE UserJpaEntity u SET u.nickname = :nickname WHERE u.id = :id")
	void updateNickname(long id, String nickname);
}
