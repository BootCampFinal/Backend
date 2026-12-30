package com.mijeong.history.application.service;

import com.mijeong.history.application.port.RoomPort;
import com.mijeong.history.application.port.UserPort;
import com.mijeong.history.application.usecase.ChangePageView;
import com.mijeong.history.application.usecase.ChangePageView.ChangeView;
import com.mijeong.history.application.usecase.ChangeQueryUseCase;
import com.mijeong.history.domain.model.ChangeLog;
import com.mijeong.history.domain.repository.ChangeLogRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class ChangeQueryService implements ChangeQueryUseCase {

	private static final int PAGE_SIZE = 50;

	private final ChangeLogRepository changeLogRepository;
	private final RoomPort roomPort;
	private final UserPort userPort;

	@Override
	public ChangePageView getChanges(long roomId, long userId, @Nullable Long before) {
		roomPort.requireMember(roomId, userId);
		// 다음 쪽이 있는지 알려고 하나 더 읽는다
		List<ChangeLog> found = changeLogRepository.findRecent(roomId, before, PAGE_SIZE + 1);
		List<ChangeLog> page = found.subList(0, Math.min(found.size(), PAGE_SIZE));
		// 나가거나 내보낸 사람의 닉네임도 찾는다
		Map<Long, String> nicknames = userPort.getNicknames(page.stream().map(ChangeLog::userId)
				.collect(Collectors.toSet()));
		Map<Long, Long> memberIds = roomPort.getMemberIds(roomId);
		// 읽는 사이에 회의실이 지워졌으면 일행 번호가 비어 있다. 다시 확인해 404를 준다
		roomPort.requireMember(roomId, userId);
		return new ChangePageView(page.stream()
				.map(log -> new ChangeView(log.id(), memberIds.get(log.userId()), nicknames.get(log.userId()),
						log.action(), log.targetType(), log.targetId(), log.targetName(), log.field(), log.oldValue(), log.newValue(), log.changedAt()))
				.toList(), found.size() > PAGE_SIZE);
	}
}
