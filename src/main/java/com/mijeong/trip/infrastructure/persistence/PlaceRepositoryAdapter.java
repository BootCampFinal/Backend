package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Place;
import com.mijeong.trip.domain.repository.PlaceRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class PlaceRepositoryAdapter implements PlaceRepository {

	private final SpringDataPlaceRepository places;

	@Override
	public long add(Place place) {
		return places.save(PlaceJpaEntity.from(place)).toDomain().id();
	}

	@Override
	public void hide(long placeId, long deletionId, Instant now) {
		places.hide(placeId, deletionId, now);
	}

	@Override
	public List<Place> findAllByRoomId(long roomId) {
		return places.findByRoomIdAndDeletionIdIsNullOrderById(roomId).stream().map(PlaceJpaEntity::toDomain).toList();
	}

	@Override
	public boolean existsInRoom(long roomId, long placeId) {
		return places.existsByIdAndRoomIdAndDeletionIdIsNull(placeId, roomId);
	}

	@Override
	public Set<Long> findAddedPublicPlaceIds(long roomId, Collection<Long> publicPlaceIds) {
		return places.findAddedPublicPlaceIds(roomId, publicPlaceIds);
	}

	@Override
	public void moveFolder(long fromFolderId, long toFolderId, Instant now) {
		places.moveFolder(fromFolderId, toFolderId, now);
	}

	@Override
	public void changeTag(long fromTagId, long toTagId, Instant now) {
		places.changeTag(fromTagId, toTagId, now);
	}
}
