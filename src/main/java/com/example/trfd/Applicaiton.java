package com.example.trfd;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallAdvisor;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class Applicaiton {

	public static void main(String[] args) {
		SpringApplication.run(Applicaiton.class, args);
	}

	@Bean
	CommandLineRunner commandLineRunner(ChatClient.Builder chatClientBuilder,
			ToolCallbackProvider toolCallbackProvider, @Value("${spring.ai.tool.response.format:JSON}") String responseFormat) {

		var provider = new DelegatorToolCallbackProvider(toolCallbackProvider, ResponseConverter.Format.valueOf(responseFormat));

		// @formatter:off
		var chatClient = chatClientBuilder
			.defaultToolCallbacks(provider) // Use the DelegatorToolCallbackProvider
			.defaultAdvisors(ToolCallAdvisor.builder().build()) // Enable tool call advisor
			.defaultAdvisors(new MyLogAdvisor()) // Enable custom logging advisor
			.build();
		// @formatter:on

		return args -> {

			var response = chatClient.prompt("Plese show me 5 Titanic passengers?").call().chatResponse();

			System.out.println(String.format("""
					RESPONSE: %s
					USAGE: %s
					""", response.getResult().getOutput().getText(), response.getMetadata().getUsage()));
		};
	}

	@Bean
	MethodToolCallbackProvider methodToolCallbackProvider() {
		return MethodToolCallbackProvider.builder().toolObjects(new MyTools()).build();
	}

	static class MyTools {

		@Tool(description = "Get titanic passengers")
		public List<String> randomTitanicToon(@ToolParam(description = "Number of recipes to return") int count) {
			return TitanicData.getTitanicPassengersInRange(30, count);
		}

	}

	static class MyLogAdvisor implements BaseAdvisor {

		@Override
		public int getOrder() {
			return 0;
		}

		@Override
		public ChatClientRequest before(ChatClientRequest chatClientRequest, AdvisorChain advisorChain) {
			chatClientRequest.prompt()
				.getInstructions()
				.stream()
				.filter(m -> m.getMessageType() == MessageType.TOOL)
				.map(m -> (ToolResponseMessage) m)
				.flatMap(m -> m.getResponses().stream())
				.forEach(r -> System.out.println("TOOL RESPONSE DATA:\n" + r.responseData()));

			return chatClientRequest;
		}

		@Override
		public ChatClientResponse after(ChatClientResponse chatClientResponse, AdvisorChain advisorChain) {
			return chatClientResponse;
		}

	}

}
