package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Tag;
import com.mijeong.trip.domain.model.TagCode;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tags")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class TagJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private String name;
	private String code;

	static TagJpaEntity from(Tag tag) {
		TagJpaEntity entity = new TagJpaEntity();
		entity.id = tag.id();
		entity.roomId = tag.roomId();
		entity.name = tag.name();
		entity.code = tag.code().name();
		return entity;
	}

	Tag toDomain() {
		return new Tag(id, roomId, name, TagCode.valueOf(code));
	}
}
