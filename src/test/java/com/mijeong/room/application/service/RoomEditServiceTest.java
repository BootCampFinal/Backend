package com.mijeong.room.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;

import com.mijeong.RoomTestData;
import com.mijeong.global.error.BusinessException;
import com.mijeong.global.error.ErrorCode;
import com.mijeong.room.application.command.CreateRoomCommand;
import com.mijeong.room.application.port.TripPlanPort;
import com.mijeong.room.application.usecase.RoomCommandUseCase;
import com.mijeong.room.application.usecase.RoomEditUseCase;
import com.mijeong.room.domain.event.RoomVersionRaisedEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

/** 뒤의 모든 회의실 기능이 쓰는 잠금, 권한, 버전과 함께 저장되는 것을 본다. */
@SpringBootTest
@RecordApplicationEvents
class RoomEditServiceTest {

	@Autowired
	RoomCommandUseCase roomCommandUseCase;
	@Autowired
	RoomEditUseCase roomEditUseCase;
	@Autowired
	TransactionTemplate transaction;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	ApplicationEvents events;
	@MockitoSpyBean
	TripPlanPort tripPlanPort;

	private RoomTestData data;
	private long owner;
	private long roomId;

	@BeforeEach
	void 회의실을_만든다() {
		data = new RoomTestData(jdbc);
		owner = data.user("영희");
		roomId = roomCommandUseCase.createRoom(new CreateRoomCommand(owner, "부산", null, null, null, null, null, null)).id();
	}

	@AfterEach
	void 만든_것을_지운다() {
		data.clear();
	}

	@Test
	void 기본_폴더를_넣다가_실패하면_회의실도_생기지_않는다() {
		doThrow(new IllegalStateException("폴더 실패")).when(tripPlanPort).createDefaults(anyLong());

		assertThatThrownBy(() -> roomCommandUseCase
				.createRoom(new CreateRoomCommand(owner, "되돌릴 회의실", null, null, null, null, null, null))).hasMessage("폴더 실패");

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM room_members WHERE user_id = ?", Integer.class, owner))
				.isOne();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM rooms WHERE name = '되돌릴 회의실'", Integer.class)).isZero();
	}

	@Test
	void 버전을_올리면_새_버전과_이벤트가_나오고_바뀐_때가_새로워진다() {
		jdbc.update("UPDATE rooms SET updated_at = '2026-01-01 00:00:00' WHERE id = ?", roomId);

		long version = transaction.execute(status -> {
			roomEditUseCase.lockForEdit(roomId, owner);
			return roomEditUseCase.raiseVersion(roomId);
		});

		assertThat(version).isEqualTo(2);
		assertThat(events.stream(RoomVersionRaisedEvent.class)).containsExactly(new RoomVersionRaisedEvent(roomId, 2));
		assertThat(jdbc.queryForObject("SELECT updated_at > '2026-06-01' FROM rooms WHERE id = ?", Boolean.class, roomId))
				.isTrue();
	}

	@Test
	void 편집자는_되고_뷰어는_403_일행이_아니면_404다() {
		long editor = data.user("철수");
		long viewer = data.user("민수");
		long removed = data.user("내보낸 이");
		data.join(roomId, editor, "EDITOR", "ACTIVE");
		data.join(roomId, viewer, "VIEWER", "ACTIVE");
		data.join(roomId, removed, "EDITOR", "REMOVED");

		lock(roomId, editor);
		assertCode(roomId, viewer, ErrorCode.FORBIDDEN);
		assertCode(roomId, removed, ErrorCode.NOT_FOUND);
		assertCode(roomId, data.user("지수"), ErrorCode.NOT_FOUND);
		assertCode(Long.MAX_VALUE, owner, ErrorCode.NOT_FOUND);
	}

	@Test
	void 트랜잭션_없이는_잠글_수_없다() {
		assertThatThrownBy(() -> roomEditUseCase.lockForEdit(roomId, owner))
				.isInstanceOf(IllegalTransactionStateException.class);
	}

	@Test
	void 여럿이_동시에_고쳐도_버전이_빠지거나_겹치지_않는다() throws Exception {
		int people = 8;
		List<Future<Long>> results = new ArrayList<>();
		try (ExecutorService pool = Executors.newFixedThreadPool(people)) {
			for (int i = 0; i < people; i++) {
				results.add(pool.submit(() -> transaction.execute(status -> {
					roomEditUseCase.lockForEdit(roomId, owner);
					return roomEditUseCase.raiseVersion(roomId);
				})));
			}
		}
		List<Long> versions = new ArrayList<>();
		for (Future<Long> result : results) {
			versions.add(result.get());
		}
		assertThat(versions).containsExactlyInAnyOrder(2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L);
	}

	@Test
	void 잠금을_기다리는_동안_내보내지면_고칠_수_없다() throws Exception {
		long editor = data.user("철수");
		data.join(roomId, editor, "EDITOR", "ACTIVE");
		CountDownLatch locked = new CountDownLatch(1);
		CountDownLatch waiting = new CountDownLatch(1);
		try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
			Future<?> removing = pool.submit(() -> transaction.executeWithoutResult(status -> {
				roomEditUseCase.lockForEdit(roomId, owner);
				locked.countDown();
				await(waiting);
				jdbc.update("UPDATE room_members SET status = 'REMOVED' WHERE room_id = ? AND user_id = ?", roomId,
						editor);
				sleep(500);
			}));
			await(locked);
			waiting.countDown();
			assertCode(roomId, editor, ErrorCode.NOT_FOUND);
			removing.get();
		}
	}

	private void lock(long room, long user) {
		transaction.executeWithoutResult(status -> roomEditUseCase.lockForEdit(room, user));
	}

	private void assertCode(long room, long user, ErrorCode code) {
		assertThatThrownBy(() -> lock(room, user))
				.isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
	}

	private static void await(CountDownLatch latch) {
		try {
			assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}
}
