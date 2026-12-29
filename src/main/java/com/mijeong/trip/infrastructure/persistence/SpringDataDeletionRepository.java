package com.mijeong.trip.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataDeletionRepository extends JpaRepository<DeletionJpaEntity, Long> {
}
