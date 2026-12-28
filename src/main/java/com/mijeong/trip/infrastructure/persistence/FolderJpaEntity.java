package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Folder;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "folders")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class FolderJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long roomId;
	private String name;
	private boolean isDefault;
	/** 지웠으면 삭제 기록 번호. 비어 있어야 보인다. */
	private Long deletionId;
	private Instant createdAt;
	private Instant updatedAt;

	static FolderJpaEntity from(Folder folder) {
		FolderJpaEntity entity = new FolderJpaEntity();
		entity.id = folder.id();
		entity.roomId = folder.roomId();
		entity.name = folder.name();
		entity.isDefault = folder.isDefault();
		entity.createdAt = folder.createdAt();
		entity.updatedAt = folder.updatedAt();
		return entity;
	}

	Folder toDomain() {
		return new Folder(id, roomId, name, isDefault, createdAt, updatedAt);
	}
}
