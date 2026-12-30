package com.mijeong.history.application.service;

import com.mijeong.history.application.command.RecordChangeCommand;
import com.mijeong.history.application.usecase.ChangeCommandUseCase;
import com.mijeong.history.domain.model.ChangeLog;
import com.mijeong.history.domain.repository.ChangeLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회의실이 잠긴 트랜잭션 안에서 부르므로 마지막 줄을 읽고 합치는 사이에 다른 줄이 끼지 않는다. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
class ChangeCommandService implements ChangeCommandUseCase {

	private final ChangeLogRepository changeLogRepository;

	@Override
	public void deleteAll(long roomId) {
		changeLogRepository.deleteAllByRoomId(roomId);
	}

	@Override
	public void record(RecordChangeCommand command) {
		ChangeLog next = new ChangeLog(null, command.roomId(), command.userId(), command.action(), command.targetType(),
				command.targetId(), command.targetName(), command.field(), command.oldValue(), command.newValue(),
				command.changedAt());
		if (next.isUnchanged()) {
			return;
		}
		ChangeLog last = next.isMergeable()
				? changeLogRepository.findLast(next.roomId(), next.targetType(), next.targetId(), next.field())
						.filter(each -> each.canMerge(next))
						// 지우거나 되돌리기 전의 줄에 합치면 목록의 순서가 어긋난다
						.filter(each -> !changeLogRepository.existsRemovalAfter(each.roomId(), each.targetType(),
								each.targetId(), each.id()))
						.orElse(null)
				: null;
		if (last == null) {
			changeLogRepository.add(next);
			return;
		}
		ChangeLog merged = last.merge(next);
		// 1분 안에 처음 값으로 되돌렸으면 남길 것이 없다
		if (merged.isUnchanged()) {
			changeLogRepository.delete(merged.id());
		} else {
			changeLogRepository.update(merged);
		}
	}
}
