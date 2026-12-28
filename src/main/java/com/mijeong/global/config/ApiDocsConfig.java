package com.mijeong.global.config;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.JsonSchema;
import io.swagger.v3.oas.models.media.Schema;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 응답의 칸은 빠지지 않으므로 API 문서에 모두 필수로 적는다. 이것이 없으면 Frontend 타입의 모든 칸이 「없을 수도 있음」이 된다.
 * null이 될 수 있는 칸에는 {@code @Nullable}을 붙인다. 요청의 칸은 {@code @NotNull} 같은 검증을 따른다.
 */
@Configuration
class ApiDocsConfig {

	@Bean
	OpenApiCustomizer requireResponseFields() {
		return openApi -> {
			if (openApi.getPaths() == null || openApi.getComponents() == null
					|| openApi.getComponents().getSchemas() == null) {
				return;
			}
			Set<String> seen = new HashSet<>();
			responseSchemas(openApi).forEach(schema -> require(schema, openApi, seen));
		};
	}

	/** springdoc이 record의 {@code @Nullable}을 읽지 못해서 직접 옮긴다. */
	@Bean
	ModelConverter markNullableFields() {
		return new ModelConverter() {
			@Override
			public Schema<?> resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
				Schema<?> schema = chain.hasNext() ? chain.next().resolve(type, context, chain) : null;
				Class<?> raw = Json.mapper().constructType(type.getType()).getRawClass();
				if (schema != null && raw.isRecord()) {
					Schema<?> model = schema.get$ref() == null ? schema : context.getDefinedModels().get(refName(schema));
					if (model != null && model.getProperties() != null) {
						markNullable(raw, model.getProperties());
					}
				}
				return schema;
			}
		};
	}

	@SuppressWarnings("rawtypes")
	private static void markNullable(Class<?> raw, Map<String, Schema> properties) {
		for (RecordComponent component : raw.getRecordComponents()) {
			if (component.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
				properties.computeIfPresent(component.getName(), (name, property) -> orNull(property));
			}
		}
	}

	private static Schema<?> orNull(Schema<?> property) {
		if (property.get$ref() != null) {
			return new JsonSchema().anyOf(List.of(property, new JsonSchema().types(Set.of("null"))));
		}
		if (property.getTypes() != null) {
			Set<String> types = new LinkedHashSet<>(property.getTypes());
			types.add("null");
			property.setTypes(types);
		}
		return property;
	}

	private static String refName(Schema<?> schema) {
		return schema.get$ref().substring(schema.get$ref().lastIndexOf('/') + 1);
	}

	private static Stream<Schema<?>> responseSchemas(OpenAPI openApi) {
		return openApi.getPaths().values().stream()
				.flatMap(path -> path.readOperations().stream())
				.filter(operation -> operation.getResponses() != null)
				.flatMap(operation -> operation.getResponses().values().stream())
				.map(response -> response.getContent())
				.filter(Objects::nonNull)
				.map(Content::values)
				.flatMap(Collection::stream)
				.map(media -> (Schema<?>) media.getSchema());
	}

	private static void require(Schema<?> schema, OpenAPI openApi, Set<String> seen) {
		if (schema == null) {
			return;
		}
		if (schema.get$ref() != null) {
			String name = refName(schema);
			if (seen.add(name)) {
				require(openApi.getComponents().getSchemas().get(name), openApi, seen);
			}
			return;
		}
		Map<String, ?> properties = schema.getProperties();
		if (properties != null) {
			schema.setRequired(new ArrayList<>(properties.keySet()));
			properties.values().forEach(property -> require((Schema<?>) property, openApi, seen));
		}
		require(schema.getItems(), openApi, seen);
		for (List<?> parts : parts(schema)) {
			parts.forEach(part -> require((Schema<?>) part, openApi, seen));
		}
	}

	private static List<List<?>> parts(Schema<?> schema) {
		return Stream.<List<?>>of(schema.getAllOf(), schema.getAnyOf(), schema.getOneOf()).filter(Objects::nonNull).toList();
	}
}
