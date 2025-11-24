package com.example.trfd;

import java.lang.reflect.Type;
import java.util.List;

import dev.toonformat.jtoon.JToon;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.execution.DefaultToolCallResultConverter;
import org.springframework.ai.tool.execution.ToolCallResultConverter;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.lang.Nullable;

// @SpringBootApplication
public class Application2 {

	public static void main(String[] args) {
		SpringApplication.run(Application2.class, args);
	}

	@Bean
	CommandLineRunner commandLineRunner(ChatClient.Builder chatClientBuilder) {

		var chatClient = chatClientBuilder.defaultTools(new MyTools()).build();

		return args -> {

			var response = chatClient.prompt("Plese show me 10 Titanic passengers?").call().chatResponse();

			System.out.println(response.getResult().getOutput().getText());

			System.out.println(response.getMetadata().getUsage());
		};
	}

	static class MyTools {

		@Tool(description = "Get random titanic passengers", resultConverter = ToonToolCallResultConverter.class)
		public List<String> randomTitanicToon(@ToolParam(description = "Number of recipes to return") int count) {
			return TitanicData.getRandomTitanicPassengers(count);
		}

	}

	public static class ToonToolCallResultConverter implements ToolCallResultConverter {

		private ToolCallResultConverter delegate = new DefaultToolCallResultConverter();

		@Override
		public String convert(@Nullable Object result, @Nullable Type returnType) {
			return JToon.encodeJson(this.delegate.convert(result, returnType));
		}

	}

}
