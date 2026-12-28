package com.mijeong.room.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataInviteRepository extends JpaRepository<InviteJpaEntity, Long> {
}
