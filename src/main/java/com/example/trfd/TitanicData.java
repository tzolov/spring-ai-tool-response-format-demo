package com.example.trfd;

import java.nio.charset.Charset;
import java.util.List;
import java.util.Random;

import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

import org.springframework.core.io.DefaultResourceLoader;

public class TitanicData {

	private static List<String> titanicPassengers = fileToList("classpath:/data/titanic.json");

	public static List<String> getRandomTitanicPassengers(int count) {
		var start = new Random().nextInt(titanicPassengers.size() - count - 1);
		return titanicPassengers.subList(start, start + count);
	}

	public static List<String> getTitanicPassengersInRange(int start, int count) {
		return titanicPassengers.subList(start, start + count);
	}

	private static List<String> fileToList(String uri) {
		try {
			var json = new DefaultResourceLoader().getResource(uri).getContentAsString(Charset.defaultCharset());
			JsonMapper mapper = JsonMapper.builder().enable(JsonReadFeature.ALLOW_NON_NUMERIC_NUMBERS).build();
			return mapper.readValue(json, List.class);
		}
		catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

}