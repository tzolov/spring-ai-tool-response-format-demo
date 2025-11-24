package com.example.trfd;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import dev.toonformat.jtoon.JToon;

public class ResponseConverter {

	public enum Format {

		TOON, YAML, XML, CSV, JSON

	}

	public static String convert(String json, Format format) {

		switch (format) {
			case JSON:
				return json;
			case YAML:
				return jsonToYaml(toJsonNode(json));
			case XML:
				return jsonToXml(toJsonNode(json));
			case CSV:
				return jsonToCsv(toJsonNode(json));
			case TOON:
				return jsonToToon(json);
		}
		throw new IllegalStateException("Unsupported format: " + format);
	}

	private static String jsonToYaml(JsonNode jsonNode) {
		try {
			return new YAMLMapper().writeValueAsString(jsonNode);
		}
		catch (IOException e) {
			throw new RuntimeException("Failed to convert JSON to YAML", e);
		}
	}

	public static String jsonToXml(JsonNode jsonNode) {
		try {
			XmlMapper xmlMapper = new XmlMapper();
			if (jsonNode.isArray()) {
				ObjectNode wrapper = xmlMapper.createObjectNode();
				wrapper.set("root", jsonNode); // or "items", "results", etc.
				return xmlMapper.writeValueAsString(wrapper);
			}

			return xmlMapper.writeValueAsString(jsonNode);
		}
		catch (Exception e) {
			throw new RuntimeException("Failed to convert JSON to XML", e);
		}
	}

	public static String jsonToCsv(JsonNode jsonNode) {
		try {
			CsvMapper csvMapper = new CsvMapper();

			ArrayNode arrayNode;

			// Normalize to array
			if (jsonNode.isArray()) {
				arrayNode = (ArrayNode) jsonNode;
			}
			else if (jsonNode.isObject()) {
				arrayNode = csvMapper.createArrayNode();
				arrayNode.add(jsonNode);
			}
			else {
				throw new IllegalArgumentException("JSON must be an object or array");
			}

			if (arrayNode.isEmpty()) {
				return ""; // Empty CSV for empty array
			}

			// Build schema from all objects (in case fields vary)
			CsvSchema.Builder schemaBuilder = CsvSchema.builder();
			Set<String> columns = new LinkedHashSet<>();

			for (JsonNode node : arrayNode) {
				if (node.isObject()) {
					node.fieldNames().forEachRemaining(columns::add);
				}
			}

			columns.forEach(schemaBuilder::addColumn);
			CsvSchema schema = schemaBuilder.build().withHeader();

			return csvMapper.writer(schema).writeValueAsString(arrayNode);

		}
		catch (Exception e) {
			throw new RuntimeException("Failed to convert JSON to CSV", e);
		}
	}

	private static JsonNode toJsonNode(String jsonString) {
		try {
			return new ObjectMapper().readTree(jsonString);
		}
		catch (IOException e) {
			throw new RuntimeException("Failed to convert JSON to XML", e);
		}
	}

	private static String jsonToToon(String jsonString) {
		return JToon.encodeJson(jsonString);
	}

}