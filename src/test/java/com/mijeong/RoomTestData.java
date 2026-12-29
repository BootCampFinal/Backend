package com.mijeong;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** 회의실 테스트가 만드는 이용자와 회의실, 장소. 실제로 커밋하므로 끝나면 {@link #clear}로 만든 것만 지운다. */
public class RoomTestData {

	private final JdbcTemplate jdbc;
	private final String emailPrefix = "room-test-" + UUID.randomUUID();

	public RoomTestData(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public long user(String nickname) {
		String email = emailPrefix + "-" + UUID.randomUUID() + "@example.com";
		jdbc.update("INSERT INTO users (email, nickname) VALUES (?, ?)", email, nickname);
		return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
	}

	public void join(long roomId, long userId, String role, String status) {
		jdbc.update("INSERT INTO room_members (room_id, user_id, role, status, joined_at) VALUES (?, ?, ?, ?, UTC_TIMESTAMP(3))",
				roomId, userId, role, status);
	}

	/** 검색되는 장소 하나. 이름은 부르는 쪽이 다른 자료와 겹치지 않게 짓는다. */
	public long publicPlace(String name, String searchName, String address, String tagCode, boolean open) {
		String key = emailPrefix + "-" + UUID.randomUUID().toString().substring(0, 8);
		jdbc.update("""
				INSERT INTO public_places
				  (source, source_key, name, search_name, address, latitude, longitude, tag_code, is_open, synced_at)
				VALUES ('STORE', ?, ?, ?, ?, 33.4996213, 126.5311884, ?, ?, UTC_TIMESTAMP(3))""", key, name, searchName,
				address, tagCode, open);
		return jdbc.queryForObject("SELECT id FROM public_places WHERE source_key = ?", Long.class, key);
	}

	public void clear() {
		jdbc.update("DELETE FROM public_places WHERE source_key LIKE '" + emailPrefix + "%'");
		String users = "(SELECT id FROM users WHERE email LIKE '" + emailPrefix + "%')";
		String rooms = "(SELECT room_id FROM room_members WHERE user_id IN " + users + ")";
		jdbc.update("DELETE FROM change_logs WHERE room_id IN " + rooms);
		// 후보지는 폴더를 지울 때 함께 지워진다
		jdbc.update("DELETE FROM folders WHERE room_id IN " + rooms);
		jdbc.update("DELETE FROM tags WHERE room_id IN " + rooms);
		jdbc.update("DELETE FROM deletions WHERE room_id IN " + rooms);
		jdbc.update("DELETE FROM rooms WHERE id IN (SELECT room_id FROM " + rooms + " r)");
		jdbc.update("DELETE FROM users WHERE email LIKE '" + emailPrefix + "%'");
	}
}
