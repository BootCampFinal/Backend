package com.mijeong.publicplace.infrastructure.runner;

import com.mijeong.publicplace.application.usecase.PublicPlaceSeedUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 서버를 켤 때 장소 자료가 비어 있으면 채운다. 레포를 받아 켜기만 해도 장소를 검색할 수 있게 한다. */
@Slf4j
@Component
@Profile("!import")
@ConditionalOnBooleanProperty("mijeong.place-seed")
@RequiredArgsConstructor
class PublicPlaceSeedRunner implements ApplicationRunner {

	private final PublicPlaceSeedUseCase useCase;

	@Override
	public void run(ApplicationArguments args) {
		int saved = useCase.fillEmpty();
		if (saved > 0) {
			log.info("비어 있던 장소 자료를 채웠습니다. {}곳", saved);
		}
	}
}
