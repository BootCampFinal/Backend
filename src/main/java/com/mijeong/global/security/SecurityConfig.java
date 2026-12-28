package com.mijeong.global.security;

import com.mijeong.global.error.ErrorCode;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;

@Configuration
class SecurityConfig {

	// 장소 자료 넣기(import)처럼 웹 서버 없이 켤 때는 HttpSecurity가 없어 만들지 않는다
	@Bean
	@ConditionalOnWebApplication
	SecurityFilterChain securityFilterChain(HttpSecurity http, CsrfTokenRepository csrfTokenRepository,
			SecurityContextRepository securityContextRepository, SecurityErrorWriter errorWriter) {
		return http
				// 여기 적지 않은 주소는 모두 로그인해야 한다. 08 1장에서 권한이 「누구나」인 API만 더한다
				.authorizeHttpRequests(auth -> auth
						// 오류를 보여 주는 내부 이동까지 막으면 모든 오류가 401로 바뀐다
						.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
						.requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login").permitAll()
						// 입장 전 확인. 회의실 이름만 알려 준다
						.requestMatchers(HttpMethod.GET, "/api/invites/{code}").permitAll()
						.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/**").permitAll()
						.anyRequest().authenticated())
				// 화면이 XSRF-TOKEN 쿠키를 읽어 X-XSRF-TOKEN 헤더로 보낸다. 로그인하지 않은 응답에도 쿠키를 준다
				.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
				.securityContext(context -> context.securityContextRepository(securityContextRepository))
				.exceptionHandling(errors -> errors
						.authenticationEntryPoint((request, response, e) -> errorWriter.write(response, ErrorCode.AUTH_REQUIRED))
						.accessDeniedHandler((request, response, e) -> errorWriter.write(response, ErrorCode.FORBIDDEN)))
				// 로그인 화면은 Frontend에 있다. 막힌 요청을 기억하려고 세션을 만들지 않는다
				.requestCache(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.build();
	}

	@Bean
	CsrfTokenRepository csrfTokenRepository() {
		return CookieCsrfTokenRepository.withHttpOnlyFalse();
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}
}
