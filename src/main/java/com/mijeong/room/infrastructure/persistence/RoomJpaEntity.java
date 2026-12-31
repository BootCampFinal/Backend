package com.mijeong.room.infrastructure.persistence;

import com.mijeong.room.domain.model.Journey;
import com.mijeong.room.domain.model.Room;
import com.mijeong.room.domain.model.RoomInfo;
import com.mijeong.room.domain.model.RoomRole;
import com.mijeong.room.domain.model.Transport;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** version은 화면에 바뀐 것을 알리는 번호다. 저장을 막는 JPA의 @Version이 아니다. */
@Entity
@Table(name = "rooms")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class RoomJpaEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String name;
	private String description;
	@JdbcTypeCode(SqlTypes.CHAR)
	private String country;
	private LocalDate startDate;
	private LocalDate endDate;
	private String departure;
	private String destination;
	private String transport;
	private String linkRole;
	private long version;
	private Instant createdAt;
	private Instant updatedAt;

	static RoomJpaEntity from(Room room) {
		RoomJpaEntity entity = new RoomJpaEntity();
		entity.id = room.getId();
		entity.name = room.getInfo().name();
		entity.description = room.getInfo().description();
		entity.country = room.getCountry();
		entity.startDate = room.getInfo().startDate();
		entity.endDate = room.getInfo().endDate();
		entity.departure = room.getJourney().departure();
		entity.destination = room.getJourney().destination();
		entity.transport = room.getJourney().transportName();
		entity.linkRole = room.getLinkRole().name();
		entity.version = room.getVersion();
		entity.createdAt = room.getCreatedAt();
		entity.updatedAt = room.getUpdatedAt();
		return entity;
	}

	Room toDomain() {
		Journey journey = new Journey(departure, destination, transport == null ? null : Transport.valueOf(transport));
		return Room.restore(id, new RoomInfo(name, description, startDate, endDate), journey, country,
				RoomRole.valueOf(linkRole), version, createdAt, updatedAt);
	}
}
