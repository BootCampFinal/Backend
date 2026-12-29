package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Place;
import com.mijeong.trip.domain.repository.PlaceRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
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
	public void update(Place place) {
		places.update(place.id(), place.name(), place.description(), place.tagId(), place.folderId(),
				place.latitude(), place.longitude(), place.updatedAt());
	}

	@Override
	public Optional<Place> find(long roomId, long placeId) {
		return places.findByIdAndRoomIdAndDeletionIdIsNull(placeId, roomId).map(PlaceJpaEntity::toDomain);
	}

	@Override
	public void hide(long placeId, long deletionId, Instant now) {
		places.hide(placeId, deletionId, now);
	}

	@Override
	public List<Place> findHidden(long deletionId) {
		return places.findByDeletionIdOrderById(deletionId).stream().map(PlaceJpaEntity::toDomain).toList();
	}

	@Override
	public void restore(long placeId, long folderId, Instant now) {
		places.restore(placeId, folderId, now);
	}

	@Override
	public void moveAllToFolder(long fromFolderId, long toFolderId, Instant now) {
		places.moveAllToFolder(fromFolderId, toFolderId, now);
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
	public void changeTag(long fromTagId, long toTagId, Instant now) {
		places.changeTag(fromTagId, toTagId, now);
	}

	@Override
	public void deleteAllByRoomId(long roomId) {
		places.deleteAllByRoomId(roomId);
	}
}
