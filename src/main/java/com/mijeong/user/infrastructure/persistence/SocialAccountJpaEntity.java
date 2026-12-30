package com.mijeong.user.infrastructure.persistence;

import com.mijeong.user.domain.model.SocialAccount;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "social_accounts")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class SocialAccountJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Getter
	private long userId;
	private String provider;
	private String providerUserId;

	static SocialAccountJpaEntity of(long userId, SocialAccount account) {
		SocialAccountJpaEntity entity = new SocialAccountJpaEntity();
		entity.userId = userId;
		entity.provider = account.provider().name();
		entity.providerUserId = account.providerUserId();
		return entity;
	}
}
