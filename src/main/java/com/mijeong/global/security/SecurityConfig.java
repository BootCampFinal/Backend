package com.mijeong.global.security;

import com.mijeong.global.error.ErrorCode;
import jakarta.servlet.DispatcherType;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;

@Configuration
@EnableConfigurationProperties(SocialLoginProperties.class)
class SecurityConfig {

	// 장소 자료 넣기(import)처럼 웹 서버 없이 켤 때는 HttpSecurity가 없어 만들지 않는다
	@Bean
	@ConditionalOnWebApplication
	SecurityFilterChain securityFilterChain(HttpSecurity http, CsrfTokenRepository csrfTokenRepository,
			SecurityContextRepository securityContextRepository, SecurityErrorWriter errorWriter,
			SocialLoginProperties socialLogin, FrontendAddress frontend,
			OAuth2UserService<OAuth2UserRequest, OAuth2User> socialUserService,
			AuthenticationSuccessHandler socialSuccess, AuthenticationFailureHandler socialFailure) {
		List<ClientRegistration> socialClients = SocialClients.of(socialLogin, frontend);
		if (!socialClients.isEmpty()) {
			// API-04. 로그인 화면은 Frontend에 있어, loginPage를 적어 서버의 기본 로그인 화면을 만들지 않는다
			InMemoryClientRegistrationRepository clients = new InMemoryClientRegistrationRepository(socialClients);
			http.oauth2Login(oauth -> oauth
					.clientRegistrationRepository(clients)
					.authorizationEndpoint(endpoint -> endpoint
							.authorizationRequestResolver(new KnownClientResolver(clients))
							.authorizationRequestRepository(new ShortLivedAuthorizationRequests()))
					// 카카오와 구글의 토큰은 로그인할 때만 쓰고 남기지 않는다
					.authorizedClientRepository(new DiscardingAuthorizedClients())
					.loginPage("/login")
					.userInfoEndpoint(userInfo -> userInfo.userService(socialUserService))
					.successHandler(socialSuccess)
					.failureHandler(socialFailure));
			// 로그인에 성공하면 LoginSession이 세션을 버리고 새로 만든다. 기본 동작처럼 그 앞에서 번호를 한 번 바꾸면, 저장되기
			// 전이라 옛 세션이 지워지지 않고 로그인 상태가 옛 번호에 남는다 (세션 고정 공격)
			http.sessionManagement(session -> session.sessionFixation(fixation -> fixation.none()));
		}
		return http
				// 여기 적지 않은 주소는 모두 로그인해야 한다. 08 1장에서 권한이 「누구나」인 API만 더한다
				.authorizeHttpRequests(auth -> auth
						// 오류를 보여 주는 내부 이동까지 막으면 모든 오류가 401로 바뀐다
						.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
						.requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login").permitAll()
						// 입장 전 확인. 회의실 이름만 알려 준다
						.requestMatchers(HttpMethod.GET, "/api/invites/{code}").permitAll()
						// API-04. 켜진 서비스는 앞의 필터가 먼저 처리하고, 나머지는 화면으로 돌려보낸다
						.requestMatchers(HttpMethod.GET, "/oauth2/authorization/{provider}").permitAll()
						// 로드 밸런서(ALB)가 서버가 살아 있는지 본다. 켜졌는지만 답한다
						.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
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
	CsrfTokenRepository csrfTokenRepository(
			@Value("${server.servlet.session.cookie.secure:#{null}}") @Nullable Boolean secure) {
		CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
		// 로그인 쿠키와 같은 설정을 따른다. 정하지 않으면 요청이 https일 때만 Secure가 붙는다
		if (secure != null) {
			repository.setCookieCustomizer(cookie -> cookie.secure(secure));
		}
		return repository;
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}
}
