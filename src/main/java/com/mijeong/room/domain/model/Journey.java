package com.mijeong.room.domain.model;

import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.FieldError;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** 어디서 어디로 무엇을 타고 가는지. 티켓에 보이는 값이고, 칸마다 정하지 않아도 된다. */
public record Journey(@Nullable String departure, @Nullable String destination, @Nullable Transport transport) {

	private static final int PLACE_MAX = 10;

	/** 앞뒤 공백은 지우고, 빈 글은 정하지 않은 것으로 본다. */
	public static Journey of(@Nullable String departure, @Nullable String destination, @Nullable String transport) {
		List<FieldError> errors = new ArrayList<>();
		String from = clean("departure", departure, errors);
		String to = clean("destination", destination, errors);
		Transport by = findTransport(transport, errors);
		if (!errors.isEmpty()) {
			throw BusinessException.invalidInput(errors);
		}
		return new Journey(from, to, by);
	}

	/** 보낸 칸만 바꾼다. 받은 것이 null이면 그 칸은 두고, 비어 있으면 비운다. */
	public Journey change(@Nullable Optional<String> newDeparture, @Nullable Optional<String> newDestination,
			@Nullable Optional<String> newTransport) {
		return of(newDeparture == null ? departure : newDeparture.orElse(null),
				newDestination == null ? destination : newDestination.orElse(null),
				newTransport == null ? transportName() : newTransport.orElse(null));
	}

	public @Nullable String transportName() {
		return transport == null ? null : transport.name();
	}

	private static @Nullable String clean(String field, @Nullable String text, List<FieldError> errors) {
		String place = text == null ? "" : text.strip();
		if (place.codePointCount(0, place.length()) > PLACE_MAX) {
			errors.add(new FieldError(field, "지역 이름은 10자까지입니다."));
		}
		return place.isEmpty() ? null : place;
	}

	private static @Nullable Transport findTransport(@Nullable String name, List<FieldError> errors) {
		if (name == null) {
			return null;
		}
		Optional<Transport> found = Arrays.stream(Transport.values()).filter(each -> each.name().equals(name)).findAny();
		if (found.isEmpty()) {
			errors.add(new FieldError("transport", "비행기, 기차, 버스, 자동차, 배 중에서 골라 주세요."));
		}
		return found.orElse(null);
	}
}
