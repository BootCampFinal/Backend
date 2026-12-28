package com.mijeong;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// 로그인은 직접 만들었으므로, Spring이 임시 이용자를 만들어 비밀번호를 로그에 찍지 않게 한다
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class MijeongApplication {

	public static void main(String[] args) {
		SpringApplication.run(MijeongApplication.class, args);
	}

}
