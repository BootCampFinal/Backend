package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Place;
import com.mijeong.trip.domain.model.PlaceSource;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "places")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class PlaceJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private long folderId;
	private long tagId;
	private String name;
	private String address;
	private BigDecimal latitude;
	private BigDecimal longitude;
	private String description;
	private String source;
	private Long publicPlaceId;
	private long createdBy;
	/** 지웠으면 삭제 기록 번호. 비어 있어야 보인다. */
	private Long deletionId;
	private Instant createdAt;
	private Instant updatedAt;

	static PlaceJpaEntity from(Place place) {
		PlaceJpaEntity entity = new PlaceJpaEntity();
		entity.id = place.id();
		entity.roomId = place.roomId();
		entity.folderId = place.folderId();
		entity.tagId = place.tagId();
		entity.name = place.name();
		entity.address = place.address();
		entity.latitude = place.latitude();
		entity.longitude = place.longitude();
		entity.description = place.description();
		entity.source = place.source().name();
		entity.publicPlaceId = place.publicPlaceId();
		entity.createdBy = place.createdBy();
		entity.createdAt = place.createdAt();
		entity.updatedAt = place.updatedAt();
		return entity;
	}

	Place toDomain() {
		return new Place(id, roomId, folderId, tagId, name, address, latitude, longitude, description,
				PlaceSource.valueOf(source), publicPlaceId, createdBy, createdAt, updatedAt);
	}
}
