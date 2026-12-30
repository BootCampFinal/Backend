package com.mijeong.publicplace.infrastructure.persistence;

import com.mijeong.publicplace.application.port.PublicPlaceFinder;
import com.mijeong.publicplace.application.port.PublicPlaceFinder.Area;
import com.mijeong.publicplace.application.port.PublicPlaceFinder.Condition;
import com.mijeong.publicplace.application.port.PublicPlaceFinder.Point;
import com.mijeong.publicplace.application.port.PublicPlaceFinder.Word;
import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class PublicPlaceJdbcFinder implements PublicPlaceFinder {

	private static final RowMapper<PublicPlaceView> VIEW = (row, number) -> new PublicPlaceView(row.getLong("id"),
			row.getString("name"), row.getString("address"), row.getBigDecimal("latitude"),
			row.getBigDecimal("longitude"), row.getString("tag_code"));

	private final JdbcTemplate jdbc;

	@Override
	public List<PublicPlaceView> search(Condition condition, long offset, int limit) {
		List<Object> values = new ArrayList<>();
		String where = where(condition, values);
		Point near = condition.near();
		String order;
		if (near == null) {
			order = "search_name LIKE ? DESC, name, id";
			values.add(condition.name() + "%");
		} else {
			// 제주 안에서는 평면 거리로 순서를 매겨도 된다. 경도 1도는 위도 1도보다 짧아 그만큼 줄인다
			order = "POW(latitude - ?, 2) + POW((longitude - ?) * ?, 2), id";
			values.add(near.latitude());
			values.add(near.longitude());
			values.add(Math.cos(Math.toRadians(near.latitude())));
		}
		values.add(limit);
		values.add(offset);
		return jdbc.query("SELECT id, name, address, latitude, longitude, tag_code FROM public_places WHERE " + where
				+ " ORDER BY " + order + " LIMIT ? OFFSET ?", VIEW, values.toArray());
	}

	@Override
	public boolean exists(Condition condition) {
		List<Object> values = new ArrayList<>();
		String where = where(condition, values);
		return !jdbc.queryForList("SELECT 1 FROM public_places WHERE " + where + " LIMIT 1", values.toArray()).isEmpty();
	}

	/**
	 * 검색어는 SQL에 붙이지 않고 ?의 값으로만 넘긴다. 기호를 뺀 글자라 LIKE의 %와 _가 섞일 수 없다.
	 * 한계: 이름 중간도 찾으므로 인덱스를 쓰지 못하고 전체를 훑는다. 전국 자료를 넣기 전에 바꿔야 한다.
	 */
	private static String where(Condition condition, List<Object> values) {
		values.add("%" + condition.name() + "%");
		StringJoiner words = new StringJoiner(" AND ", "(", ")");
		for (Word word : condition.words()) {
			StringJoiner any = new StringJoiner(" OR ", "(", ")");
			any.add("search_name LIKE ?");
			values.add("%" + word.text() + "%");
			if (word.address() != null) {
				// 검색어에서는 기호를 뺐으므로 번지의 하이픈도 빼고 견준다
				any.add("REPLACE(address, '-', '') LIKE ?");
				values.add("%" + word.address() + "%");
			}
			if (word.tagCode() != null) {
				any.add("tag_code = ?");
				values.add(word.tagCode());
			}
			words.add(any.toString());
		}
		String where = "is_open = 1 AND (search_name LIKE ? OR " + words + ")";
		Area area = condition.area();
		if (area == null) {
			return where;
		}
		values.add(area.south());
		values.add(area.north());
		values.add(area.west());
		values.add(area.east());
		return where + " AND latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?";
	}

	@Override
	public Optional<PublicPlaceView> find(long publicPlaceId) {
		return jdbc.query("SELECT id, name, address, latitude, longitude, tag_code FROM public_places WHERE id = ?",
				VIEW, publicPlaceId).stream().findFirst();
	}
}
