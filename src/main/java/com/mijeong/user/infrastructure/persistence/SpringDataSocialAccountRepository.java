package com.mijeong.user.infrastructure.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataSocialAccountRepository extends JpaRepository<SocialAccountJpaEntity, Long> {

	Optional<SocialAccountJpaEntity> findByProviderAndProviderUserId(String provider, String providerUserId);
}
