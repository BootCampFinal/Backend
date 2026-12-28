package com.mijeong.publicplace.infrastructure.persistence;

import com.mijeong.publicplace.application.port.PublicPlaceFinder;
import com.mijeong.publicplace.application.usecase.PublicPlaceView;
import java.util.List;
import java.util.Optional;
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

	/** searchName에는 기호가 없어 LIKE의 %와 _가 섞일 수 없다. 이름이 같은 곳은 번호 순서라 쪽을 넘겨도 겹치지 않는다. */
	@Override
	public List<PublicPlaceView> search(String searchName, long offset, int limit) {
		// 한계: 이름 중간도 찾으므로 인덱스를 쓰지 못하고 전체를 훑는다. 전국 자료를 넣기 전에 바꿔야 한다
		return jdbc.query("""
				SELECT id, name, address, latitude, longitude, tag_code FROM public_places
				WHERE is_open = 1 AND search_name LIKE ?
				ORDER BY search_name LIKE ? DESC, name, id
				LIMIT ? OFFSET ?""", VIEW, "%" + searchName + "%", searchName + "%", limit, offset);
	}

	@Override
	public Optional<PublicPlaceView> find(long publicPlaceId) {
		return jdbc.query("SELECT id, name, address, latitude, longitude, tag_code FROM public_places WHERE id = ?",
				VIEW, publicPlaceId).stream().findFirst();
	}
}
