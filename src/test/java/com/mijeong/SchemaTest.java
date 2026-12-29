package com.mijeong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** V1__init.sql이 Docs의 07 데이터 3장과 같은지, DB가 잘못된 값을 막는지 본다. */
@SpringBootTest
@Transactional
class SchemaTest {

	private static final String NOW = "'2026-01-01 00:00:00.000'";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private Flyway flyway;

	@Test
	void 테이블이_모두_있다() {
		assertThat(jdbc.queryForList("""
				SELECT LOWER(table_name) FROM information_schema.tables
				WHERE table_schema = DATABASE()""", String.class))
				.contains("users", "social_accounts", "rooms", "room_members", "invites", "edit_requests",
						"folders", "tags", "public_places", "places", "plan_items", "deletions",
						"deletion_moved_places", "change_logs", "spring_session", "spring_session_attributes");
	}

	/** Linux의 MySQL은 테이블 이름의 대소문자를 가린다. Spring Session은 대문자로 찾는다. */
	@Test
	void 세션_테이블은_대문자_이름으로_찾아진다() {
		assertThat(count("SPRING_SESSION", "1 = 1")).isNotNegative();
		assertThat(count("SPRING_SESSION_ATTRIBUTES", "1 = 1")).isNotNegative();
	}

	@Test
	void 다시_켜도_마이그레이션을_또_하지_않는다() {
		assertThat(flyway.migrate().migrationsExecuted).isZero();
	}

	@Test
	void 외래_키는_07에_적힌_13개뿐이다() {
		assertThat(jdbc.queryForList("""
				SELECT CONCAT(k.table_name, '.', k.column_name, ' > ', k.referenced_table_name, ' ', r.delete_rule)
				FROM information_schema.key_column_usage k
				JOIN information_schema.referential_constraints r
				  ON r.constraint_schema = k.constraint_schema AND r.constraint_name = k.constraint_name
				WHERE k.table_schema = DATABASE() AND k.referenced_table_name IS NOT NULL
				  AND LOWER(k.table_name) NOT LIKE 'spring%'""", String.class))
				.containsExactlyInAnyOrder(
						"social_accounts.user_id > users CASCADE",
						"room_members.room_id > rooms CASCADE",
						"invites.room_id > rooms CASCADE",
						"edit_requests.room_id > rooms CASCADE",
						"edit_requests.member_id > room_members CASCADE",
						"folders.deletion_id > deletions CASCADE",
						"places.folder_id > folders CASCADE",
						"places.tag_id > tags RESTRICT",
						"places.deletion_id > deletions CASCADE",
						"plan_items.place_id > places CASCADE",
						"plan_items.deletion_id > deletions CASCADE",
						"deletion_moved_places.deletion_id > deletions CASCADE",
						"deletion_moved_places.place_id > places CASCADE");
	}

	@ParameterizedTest
	@CsvSource(nullValues = "없음", value = {
			"2026-01-01, 2026-01-31", // 31일
			"2026-01-02, 2026-01-01", // 거꾸로
			"2026-01-01, 없음",
			"없음, 2026-01-01" })
	void 잘못된_여행_기간은_막는다(String start, String end) {
		assertBlocked("ck_rooms_period", () -> insertRoom(start, end));
	}

	@ParameterizedTest
	@CsvSource(nullValues = "없음", value = {
			"2026-01-01, 2026-01-30", // 30일
			"2026-01-01, 2026-01-01",
			"없음, 없음" })
	void 맞는_여행_기간은_들어간다(String start, String end) {
		assertThatCode(() -> insertRoom(start, end)).doesNotThrowAnyException();
	}

	@Test
	void 정해진_값이_아니면_막는다() {
		Fixture f = new Fixture();
		assertBlocked("ck_social_provider", () -> insert("social_accounts",
				"user_id, provider, provider_user_id", f.user + ", 'NAVER', '1'"));
		assertBlocked("ck_rooms_link_role", () -> insert("rooms", "name, link_role", "'방', 'OWNER'"));
		assertBlocked("ck_member_role", () -> insert("room_members",
				"room_id, user_id, role, joined_at", f.room + ", 999, 'GUEST', " + NOW));
		assertBlocked("ck_member_status", () -> insert("room_members",
				"room_id, user_id, role, status, joined_at", f.room + ", 999, 'VIEWER', 'BANNED', " + NOW));
		assertBlocked("ck_request_status", () -> insert("edit_requests",
				"room_id, member_id, status", f.room + ", " + f.member + ", 'DONE'"));
		assertBlocked("ck_tag_code", () -> insert("tags", "room_id, name, code", f.room + ", '숙소', 'STAY'"));
		assertBlocked("ck_public_source", () -> insertPublicPlace("KAKAO", "1"));
		assertBlocked("ck_place_source", () -> insertPlace(f, "KAKAO"));
		assertBlocked("ck_deletion_type", () -> insert("deletions",
				"room_id, user_id, target_type, target_id", f.room + ", " + f.user + ", 'ROOM', 1"));
		assertBlocked("ck_change_action", () -> insertChange("RENAME", "PLACE"));
		assertBlocked("ck_change_type", () -> insertChange("CREATE", "INVITE"));
		assertBlocked("ck_item_day", () -> insertPlanItem(f, "0"));
		assertBlocked("ck_item_day", () -> insertPlanItem(f, "31"));
	}

	@Test
	void 정해진_값은_모두_들어간다() {
		Fixture f = new Fixture();
		assertThatCode(() -> {
			for (String provider : new String[] { "KAKAO", "GOOGLE" }) {
				insert("social_accounts", "user_id, provider, provider_user_id",
						f.user + ", '" + provider + "', 'schema-test'");
			}
			for (String role : new String[] { "EDITOR", "VIEWER" }) {
				insert("rooms", "name, link_role", "'방', '" + role + "'");
			}
			long otherUser = f.user;
			for (String role : new String[] { "OWNER", "EDITOR", "VIEWER" }) {
				for (String status : new String[] { "ACTIVE", "LEFT", "REMOVED" }) {
					insert("room_members", "room_id, user_id, role, status, joined_at",
							"%d, %d, '%s', '%s', %s".formatted(f.room, ++otherUser, role, status, NOW));
				}
			}
			for (String code : new String[] { "SIGHT", "FOOD", "CAFE", "SHOP", "ETC", "CUSTOM" }) {
				insert("tags", "room_id, name, code", "%d, '%s', '%s'".formatted(f.room, code, code));
			}
			for (String source : new String[] { "STORE", "TOUR" }) {
				insertPublicPlace(source, "schema-test");
			}
			insertPlace(f, "PUBLIC");
			insertPlace(f, "PIN");
			for (String type : new String[] { "PLACE", "FOLDER", "PLAN_ITEM", "STAY" }) {
				insert("deletions", "room_id, user_id, target_type, target_id",
						"%d, %d, '%s', 1".formatted(f.room, f.user, type));
			}
		}).doesNotThrowAnyException();
	}

	private void insertChange(String action, String targetType) {
		insert("change_logs", "room_id, user_id, action, target_type, target_id, target_name, changed_at",
				"1, 1, '%s', '%s', 1, '이름', %s".formatted(action, targetType, NOW));
	}

	@Test
	void 경계에_있는_값은_들어간다() {
		Fixture f = new Fixture();
		assertThatCode(() -> {
			insertPlanItem(f, "1");
			insertPlanItem(f, "30");
			insertPlanItem(f, "NULL");
			for (String status : new String[] { "PENDING", "APPROVED", "REJECTED", "CANCELED" }) {
				insert("edit_requests", "room_id, member_id, status",
						f.room + ", " + f.member + ", '" + status + "'");
			}
		}).doesNotThrowAnyException();
	}

	@Test
	void 겹치면_안_되는_값은_막는다() {
		Fixture f = new Fixture();
		insert("users", "email, nickname", "'schema-test@example.com', '하나'");
		assertBlocked("uk_users_email",
				() -> insert("users", "email, nickname", "'schema-test@example.com', '둘'"));
		insert("social_accounts", "user_id, provider, provider_user_id", f.user + ", 'KAKAO', 'schema-test'");
		assertBlocked("uk_social_accounts_provider", () -> insert("social_accounts",
				"user_id, provider, provider_user_id", f.user + ", 'KAKAO', 'schema-test'"));
		assertBlocked("uk_room_members_room_user", () -> insert("room_members",
				"room_id, user_id, role, joined_at", f.room + ", " + f.user + ", 'VIEWER', " + NOW));
		insertInvite(f, "schema-test");
		assertBlocked("uk_invites_code", () -> insertInvite(f, "schema-test"));
		assertBlocked("uk_tags_room_name", () -> insert("tags", "room_id, name, code", f.room + ", '기타', 'CUSTOM'"));
		insertPublicPlace("TOUR", "schema-test");
		assertBlocked("uk_public_places_source", () -> insertPublicPlace("TOUR", "schema-test"));
	}

	@Test
	void 이메일이_없는_이용자는_여럿이어도_되고_초대_코드는_대소문자를_구분한다() {
		Fixture f = new Fixture();
		assertThatCode(() -> {
			insert("users", "nickname", "'하나'");
			insert("users", "nickname", "'둘'");
			insertInvite(f, "schema-test");
			insertInvite(f, "SCHEMA-TEST");
		}).doesNotThrowAnyException();
	}

	@Test
	void 쓰고_있는_태그는_지울_수_없다() {
		Fixture f = new Fixture();
		assertBlocked("fk_places_tag", () -> jdbc.update("DELETE FROM tags WHERE id = ?", f.tag));
	}

	@Test
	void 정해진_순서로_회의실을_지우면_그_회의실_것만_모두_사라진다() {
		Fixture gone = new Fixture();
		Fixture kept = new Fixture();
		for (Fixture f : new Fixture[] { gone, kept }) {
			insertInvite(f, "schema-test-" + f.room);
			insert("edit_requests", "room_id, member_id", f.room + ", " + f.member);
			long deletion = insert("deletions", "room_id, user_id, target_type, target_id",
					f.room + ", " + f.user + ", 'FOLDER', " + f.folder);
			insert("folders", "room_id, name, deletion_id", f.room + ", '지운 폴더', " + deletion);
			insertPlanItem(f, "1");
			jdbc.update("UPDATE plan_items SET deletion_id = ? WHERE room_id = ?", deletion, f.room);
			jdbc.update("INSERT INTO deletion_moved_places (deletion_id, place_id) VALUES (?, ?)", deletion, f.place);
		}

		for (String table : new String[] { "places", "folders", "tags", "deletions" }) {
			jdbc.update("DELETE FROM " + table + " WHERE room_id = ?", gone.room);
		}
		jdbc.update("DELETE FROM rooms WHERE id = ?", gone.room);

		for (String table : new String[] { "room_members", "invites", "edit_requests", "folders", "tags",
				"places", "plan_items", "deletions" }) {
			assertThat(count(table, "room_id = " + gone.room)).as(table).isZero();
			assertThat(count(table, "room_id = " + kept.room)).as(table).isPositive();
		}
		assertThat(count("deletion_moved_places", "place_id = " + gone.place)).isZero();
		assertThat(count("deletion_moved_places", "place_id = " + kept.place)).isOne();
	}

	/** 이용자, 회의실, 일행, 폴더, 태그, 후보지를 하나씩 넣는다. */
	private class Fixture {

		final long user = insert("users", "nickname", "'영희'");
		final long room = insertRoom(null, null);
		final long member = insert("room_members", "room_id, user_id, role, joined_at",
				room + ", " + user + ", 'OWNER', " + NOW);
		final long folder = insert("folders", "room_id, name, is_default", room + ", '기본', 1");
		final long tag = insert("tags", "room_id, name, code", room + ", '기타', 'ETC'");
		final long place = insertPlace(this, "PIN");

	}

	private long insertRoom(String start, String end) {
		jdbc.update("INSERT INTO rooms (name, start_date, end_date) VALUES ('방', ?, ?)", start, end);
		return lastId();
	}

	private long insertPlace(Fixture f, String source) {
		return insert("places", "room_id, folder_id, tag_id, name, latitude, longitude, source, created_by",
				"%d, %d, %d, '장소', 33.5, 126.5, '%s', %d".formatted(f.room, f.folder, f.tag, source, f.user));
	}

	private void insertPlanItem(Fixture f, String day) {
		insert("plan_items", "room_id, place_id, day_number, position, created_by",
				"%d, %d, %s, 0, %d".formatted(f.room, f.place, day, f.user));
	}

	private void insertInvite(Fixture f, String code) {
		insert("invites", "room_id, code, expires_at", f.room + ", '" + code + "', " + NOW);
	}

	private void insertPublicPlace(String source, String key) {
		insert("public_places", "source, source_key, name, search_name, latitude, longitude, synced_at",
				"'%s', '%s', '장소', '장소', 33.5, 126.5, %s".formatted(source, key, NOW));
	}

	private long insert(String table, String columns, String values) {
		jdbc.update("INSERT INTO " + table + " (" + columns + ") VALUES (" + values + ")");
		return lastId();
	}

	private long lastId() {
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private int count(String table, String where) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + where, Integer.class);
	}

	/** 다른 이유로 실패한 것을 통과로 보지 않도록 제약 이름까지 본다. */
	private void assertBlocked(String constraint, Runnable action) {
		assertThatThrownBy(action::run).isInstanceOf(DataAccessException.class).hasMessageContaining(constraint);
	}

}
