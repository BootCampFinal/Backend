package com.mijeong.publicplace.infrastructure.runner;

import com.mijeong.publicplace.application.usecase.PlaceSource;
import com.mijeong.publicplace.application.usecase.PublicPlaceImportUseCase;
import com.mijeong.publicplace.application.usecase.PublicPlaceImportUseCase.ImportResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** import 프로필로 켰을 때만 자료를 넣고 끝난다. 평소에 서버를 켤 때는 만들어지지 않는다. */
@Component
@Profile("import")
class PublicPlaceImportRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(PublicPlaceImportRunner.class);

	private final PublicPlaceImportUseCase useCase;
	private final PlaceSource source;

	PublicPlaceImportRunner(PublicPlaceImportUseCase useCase, @Value("${import.source}") PlaceSource source) {
		this.useCase = useCase;
		this.source = source;
	}

	@Override
	public void run(ApplicationArguments args) {
		ImportResult result = useCase.importFrom(source);
		log.info("{} 자료를 넣었습니다. 읽음 {}, 저장 {}, 영업하지 않는 곳으로 바뀜 {}", source, result.read(), result.saved(),
				result.closed());
	}

}
