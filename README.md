# Spring AI Tool Response Format Converter

A demo project showing how to convert Spring AI tool responses from JSON to alternative formats like TOON, XML, CSV, and YAML.

Related the [Beyond JSON: Converting Spring AI Tool Response Formats to TOON, XML, CSV, YAML, ...](https://spring.io/blog/2025/11/25/spring-ai-tool-response-formats) blog post.

## What This Does

Demonstrates two approaches to convert tool calling response formats in Spring AI:
- **Approach 1**: Per-tool configuration using `ToolCallResultConverter`
- **Approach 2**: Global configuration using custom `ToolCallbackProvider`

## Quick Start

```bash
# Run with default JSON format
./mvnw spring-boot:run

# Run with TOON format
./mvnw spring-boot:run -Dspring.ai.tool.response.format=TOON

# Run with other formats
./mvnw spring-boot:run -Dspring.ai.tool.response.format=YAML
./mvnw spring-boot:run -Dspring.ai.tool.response.format=XML
./mvnw spring-boot:run -Dspring.ai.tool.response.format=CSV
```

## Supported Formats

| Format | Use Case | Token Efficiency |
|--------|----------|------------------|
| **JSON** | Default, universal | Baseline |
| **TOON** | Compact, LLM-optimized | ~15% fewer tokens |
| **CSV** | Tabular data | ~18% fewer tokens |
| **YAML** | Human-readable | Similar to JSON |
| **XML** | Structured data | ~18% more tokens |

## Implementation Examples

### Approach 1: Per-Tool (Simple)

```java
@Tool(description = "Get passengers", 
      resultConverter = ToonToolCallResultConverter.class)
public List<String> getTitanicPassengers(int count) {
    return TitanicData.getRandomTitanicPassengers(count);
}
```

See: [`Application2.java`](src/main/java/com/example/trfd/Application2.java)

### Approach 2: Global (Flexible)

```java
@Bean
CommandLineRunner runner(ChatClient.Builder builder,
                        ToolCallbackProvider provider) {
    var wrapped = new DelegatorToolCallbackProvider(
        provider, 
        ResponseConverter.Format.TOON
    );
    
    var client = builder.defaultToolCallbacks(wrapped).build();
    // Use client...
}
```

See: [`Application.java`](src/main/java/com/example/trfd/Application.java)

## Key Components

- **[`DelegatorToolCallbackProvider`](src/main/java/com/example/trfd/DelegatorToolCallbackProvider.java)**: Wraps tool providers to inject format conversion
- **[`ResponseConverter`](src/main/java/com/example/trfd/ResponseConverter.java)**: Handles JSON→TOON/XML/CSV/YAML conversion
- **[`TitanicData`](src/main/java/com/example/trfd/TitanicData.java)**: Sample data provider for demo

## Configuration

Set format via application properties:

```properties
spring.ai.tool.response.format=TOON
```

Or programmatically:

```java
@Bean
public DelegatorToolCallbackProvider provider(
    ToolCallbackProvider delegate,
    @Value("${spring.ai.tool.response.format:JSON}") String format) {
    return new DelegatorToolCallbackProvider(
        delegate, 
        ResponseConverter.Format.valueOf(format)
    );
}
```

## Learn More

See related blog: [Beyond JSON: Converting Spring AI Tool Response Formats to TOON, XML, CSV, YAML, ...](https://spring.io/blog/2025/11/25/spring-ai-tool-response-formats) for:
- Detailed implementation guide
- Format comparison and benchmarks
- Best practices and recommendations
- Complete code examples

## License

Apache 2.0
