package com.mijeong.trip.infrastructure.persistence;

import com.mijeong.trip.domain.model.Tag;
import com.mijeong.trip.domain.repository.TagRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class TagRepositoryAdapter implements TagRepository {

	private final SpringDataTagRepository tags;

	@Override
	public void addAll(List<Tag> newTags) {
		tags.saveAll(newTags.stream().map(TagJpaEntity::from).toList());
	}

	@Override
	public long add(Tag tag) {
		return tags.save(TagJpaEntity.from(tag)).toDomain().id();
	}

	@Override
	public boolean existsByName(long roomId, String name) {
		return tags.existsByRoomIdAndName(roomId, name);
	}

	@Override
	public void delete(long tagId) {
		tags.deleteById(tagId);
	}

	@Override
	public List<Tag> findAllByRoomId(long roomId) {
		return tags.findByRoomIdOrderById(roomId).stream().map(TagJpaEntity::toDomain).toList();
	}

	@Override
	public void deleteAllByRoomId(long roomId) {
		tags.deleteAllByRoomId(roomId);
	}
}
