package com.mijeong.user.infrastructure.persistence;

import com.mijeong.user.domain.model.User;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class UserJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String email;
	private String passwordHash;
	private String nickname;
	private Instant createdAt;

	static UserJpaEntity from(User user) {
		UserJpaEntity entity = new UserJpaEntity();
		entity.id = user.getId();
		entity.email = user.getEmail();
		entity.passwordHash = user.getPasswordHash();
		entity.nickname = user.getNickname();
		entity.createdAt = user.getCreatedAt();
		return entity;
	}

	User toDomain() {
		return User.restore(id, email, passwordHash, nickname, createdAt);
	}
}
