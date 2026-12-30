package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.EditRequest;
import com.mijeong.room.domain.model.EditRequestStatus;
import com.mijeong.room.domain.repository.EditRequestRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class EditRequestRepositoryAdapter implements EditRequestRepository {

	private static final String PENDING = EditRequestStatus.PENDING.name();

	private final SpringDataEditRequestRepository requests;

	@Override
	public long add(EditRequest request) {
		return requests.save(EditRequestJpaEntity.from(request)).toDomain().id();
	}

	@Override
	public void update(EditRequest request) {
		requests.findById(request.id()).orElseThrow().changeStatus(request);
	}

	@Override
	public Optional<EditRequest> find(long roomId, long requestId) {
		return requests.findByIdAndRoomId(requestId, roomId).map(EditRequestJpaEntity::toDomain);
	}

	@Override
	public Optional<EditRequest> findPending(long roomId, long memberId) {
		return requests.findByRoomIdAndMemberIdAndStatus(roomId, memberId, PENDING).map(EditRequestJpaEntity::toDomain);
	}

	@Override
	public Optional<EditRequest> findLatest(long roomId, long memberId) {
		return requests.findFirstByRoomIdAndMemberIdOrderByIdDesc(roomId, memberId).map(EditRequestJpaEntity::toDomain);
	}

	@Override
	public List<EditRequest> findAllPending(long roomId) {
		return requests.findByRoomIdAndStatusOrderById(roomId, PENDING).stream().map(EditRequestJpaEntity::toDomain)
				.toList();
	}
}
