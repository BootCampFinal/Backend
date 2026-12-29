package com.mijeong.trip.domain.repository;

import com.mijeong.trip.domain.model.Deletion;

public interface DeletionRepository {

	/** 새 번호를 돌려준다. */
	long add(Deletion deletion);
}
