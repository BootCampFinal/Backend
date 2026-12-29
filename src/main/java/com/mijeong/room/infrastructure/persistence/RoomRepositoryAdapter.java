package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.Room;
import com.mijeong.room.domain.repository.RoomRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class RoomRepositoryAdapter implements RoomRepository {

	private final SpringDataRoomRepository rooms;

	@Override
	public Room add(Room room) {
		return rooms.save(RoomJpaEntity.from(room)).toDomain();
	}

	@Override
	public void update(Room room) {
		rooms.save(RoomJpaEntity.from(room));
	}

	@Override
	public Optional<Room> findById(long roomId) {
		return rooms.findById(roomId).map(RoomJpaEntity::toDomain);
	}

	@Override
	public List<Room> findAllRecentFirst(Collection<Long> roomIds) {
		return rooms.findByIdInOrderByUpdatedAtDescIdDesc(roomIds).stream().map(RoomJpaEntity::toDomain).toList();
	}

	@Override
	public boolean lock(long roomId) {
		return rooms.lock(roomId).isPresent();
	}

	@Override
	public void delete(long roomId) {
		rooms.deleteRoomById(roomId);
	}

	@Override
	public long raiseVersion(long roomId, Instant now) {
		rooms.raiseVersion(roomId, now);
		return rooms.findVersion(roomId);
	}
}
