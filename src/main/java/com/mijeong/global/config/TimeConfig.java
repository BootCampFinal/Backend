package com.mijeong.global.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class TimeConfig {

	/** 지금 시각이 필요하면 now()를 바로 부르지 않고 이 Clock을 주입받아 쓴다. */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}
}
