package com.mijeong.trip.application.service;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.trip.application.port.RoomPort;
import com.mijeong.trip.application.usecase.AddedView;
import com.mijeong.trip.application.usecase.TagCommandUseCase;
import com.mijeong.trip.application.usecase.TagRemovedView;
import com.mijeong.trip.domain.event.TripContentChangedEvent;
import com.mijeong.trip.domain.event.TripContentChangedEvent.TargetType;
import com.mijeong.trip.domain.model.Tag;
import com.mijeong.trip.domain.model.TagCode;
import com.mijeong.trip.domain.repository.PlaceRepository;
import com.mijeong.trip.domain.repository.TagRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
class TagCommandService implements TagCommandUseCase {

	private final TagRepository tagRepository;
	private final PlaceRepository placeRepository;
	private final RoomPort roomPort;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	@Override
	public AddedView createTag(long roomId, long userId, @Nullable String name) {
		roomPort.lockForEdit(roomId, userId);
		Tag tag = Tag.create(roomId, name);
		// 회의실을 잠근 뒤에 보므로 두 사람이 동시에 만들어도 하나만 들어간다
		if (tagRepository.existsByName(roomId, tag.name())) {
			throw new BusinessException(ErrorCode.CONFLICT, "이미 있는 태그입니다.");
		}
		long tagId = tagRepository.add(tag);
		events.publishEvent(TripContentChangedEvent.created(roomId, userId, TargetType.TAG, tagId, tag.name(),
				clock.instant()));
		return new AddedView(tagId, roomPort.raiseVersion(roomId));
	}

	@Override
	public TagRemovedView deleteTag(long roomId, long userId, long tagId) {
		roomPort.lockForEdit(roomId, userId);
		List<Tag> tags = tagRepository.findAllByRoomId(roomId);
		// 다른 회의실의 태그는 없는 태그와 같다 (X-09)
		Tag tag = tags.stream().filter(each -> each.id() == tagId).findFirst()
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (!tag.isDeletable()) {
			throw new BusinessException(ErrorCode.CONFLICT, "처음부터 있는 태그는 지울 수 없습니다.");
		}
		long etcTagId = tags.stream().filter(each -> each.code() == TagCode.ETC).findFirst().orElseThrow().id();
		// 후보지가 태그를 가리키므로 먼저 바꾸고 지운다
		Instant now = clock.instant();
		placeRepository.changeTag(tagId, etcTagId, now);
		tagRepository.delete(tagId);
		// 기타로 바뀐 후보지는 따로 적지 않는다
		events.publishEvent(TripContentChangedEvent.deleted(roomId, userId, TargetType.TAG, tagId, tag.name(), now));
		return new TagRemovedView(roomPort.raiseVersion(roomId));
	}
}
