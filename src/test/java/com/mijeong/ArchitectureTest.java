package com.mijeong;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Map;
import java.util.Set;

/** Docs의 conventions.md에 「자동」이라고 적힌 Backend 규칙. 규칙이 바뀌면 그 문서와 함께 고친다. */
@AnalyzeClasses(packages = "com.mijeong", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

	private static final String ROOT = "com.mijeong";
	private static final Set<String> ALL = Set.of("presentation", "application", "domain", "infrastructure");

	/** 부를 수 있는 기능. conventions.md의 「기능」 표와 같아야 한다. */
	private static final Map<String, Set<String>> CALLS = Map.of(
			"user", Set.of(),
			"room", Set.of("user"),
			"publicplace", Set.of(),
			"trip", Set.of("room", "publicplace"),
			"realtime", Set.of("room"),
			"history", Set.of("user", "room", "trip"),
			"state", Set.of("user", "room", "trip", "realtime"));

	/** 네 계층을 다 두지 않는 폴더. */
	private static final Map<String, Set<String>> LAYERS = Map.of(
			"publicplace", Set.of("application", "infrastructure"),
			"realtime", Set.of("application", "domain", "infrastructure"),
			"state", Set.of("presentation", "application"));

	@ArchTest
	static final ArchRule 규칙1_domain은_바깥을_모른다 = noClasses().that().resideInAPackage(ROOT + ".*.domain..")
			.should().dependOnClassesThat().resideInAnyPackage(
					ROOT + ".*.presentation..", ROOT + ".*.application..", ROOT + ".*.infrastructure..",
					"org.springframework..", "jakarta.persistence..", "org.hibernate..")
			.allowEmptyShould(true);

	@ArchTest
	static final ArchRule 규칙1_application은_바깥을_모른다 = noClasses().that().resideInAPackage(ROOT + ".*.application..")
			.should().dependOnClassesThat().resideInAnyPackage(
					ROOT + ".*.presentation..", ROOT + ".*.infrastructure..",
					"org.springframework.data.jpa..", "jakarta.persistence..", "org.hibernate..")
			.allowEmptyShould(true);

	@ArchTest
	static final ArchRule 규칙1_presentation은_UseCase만_부른다 = noClasses().that().resideInAPackage(ROOT + ".*.presentation..")
			.should().dependOnClassesThat().resideInAnyPackage(
					ROOT + ".*.domain.model..", ROOT + ".*.domain.repository..", ROOT + ".*.infrastructure..")
			.allowEmptyShould(true);

	@ArchTest
	static final ArchRule 규칙2와_3_기능은_정한_문과_방향으로만_부른다 = classes().should(callOtherFeaturesOnlyThroughDoors());

	@ArchTest
	static final ArchRule 규칙3_표에_있는_폴더만_쓴다 = classes().should(resideInKnownFolder());

	@ArchTest
	static final ArchRule 규칙5_public_setter가_없다 = noMethods().that().areDeclaredInClassesThat(areInFeature())
			.and().doNotHaveModifier(JavaModifier.STATIC)
			.should().bePublic().andShould().haveNameMatching("set[A-Z].*")
			.allowEmptyShould(true);

	private static DescribedPredicate<JavaClass> areInFeature() {
		return DescribedPredicate.describe("기능 안에 있다", c -> CALLS.containsKey(feature(c)));
	}

	private static ArchCondition<JavaClass> callOtherFeaturesOnlyThroughDoors() {
		return new ArchCondition<>("다른 기능을 application/usecase와 domain/event로만 부른다") {
			@Override
			public void check(JavaClass from, ConditionEvents events) {
				from.getDirectDependenciesFromSelf().forEach(d -> {
					JavaClass to = d.getTargetClass().getBaseComponentType();
					if (isInside(to) && !feature(to).equals(feature(from)) && !isAllowed(from, to)) {
						events.add(SimpleConditionEvent.violated(from, d.getDescription()));
					}
				});
			}
		};
	}

	private static boolean isAllowed(JavaClass from, JavaClass to) {
		String me = feature(from);
		String other = feature(to);
		if (me.isEmpty() || other.equals("global")) {
			return true;
		}
		if (!CALLS.getOrDefault(me, Set.of()).contains(other)) {
			return false;
		}
		// 예외: room이 trip에 시키는 일은 trip이 room의 TripPlanPort를 구현한다
		if (from.getName().startsWith(ROOT + ".trip.infrastructure.adapter.RoomTripPlanAdapter")
				&& to.getName().startsWith(ROOT + ".room.application.port.TripPlanPort")) {
			return true;
		}
		boolean caller = layer(from).equals("infrastructure") || me.equals("state") && layer(from).equals("application");
		String door = to.getPackageName() + ".";
		return caller && (door.startsWith(ROOT + "." + other + ".application.usecase.")
				|| door.startsWith(ROOT + "." + other + ".domain.event."));
	}

	private static ArchCondition<JavaClass> resideInKnownFolder() {
		return new ArchCondition<>("conventions.md의 표에 있는 기능과 계층에 있다") {
			@Override
			public void check(JavaClass c, ConditionEvents events) {
				String me = feature(c);
				boolean known = me.isEmpty() || me.equals("global")
						|| CALLS.containsKey(me) && LAYERS.getOrDefault(me, ALL).contains(layer(c));
				if (!known) {
					events.add(SimpleConditionEvent.violated(c, c.getName() + ": 표에 없는 기능이나 계층입니다"));
				}
			}
		};
	}

	private static boolean isInside(JavaClass c) {
		return c.getPackageName().equals(ROOT) || c.getPackageName().startsWith(ROOT + ".");
	}

	private static String feature(JavaClass c) {
		return part(c, 2);
	}

	private static String layer(JavaClass c) {
		return part(c, 3);
	}

	private static String part(JavaClass c, int index) {
		String[] parts = c.getPackageName().split("\\.");
		return parts.length > index ? parts[index] : "";
	}
}
