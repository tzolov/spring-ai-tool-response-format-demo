# Blog Post Instructions: Tool Response Format Conversion in Spring AI

## Title
**Beyond JSON: Converting Spring AI Tool Response Formats to TOON, XML, CSV, and YAML**

## Introduction

Write an introduction that explains:
- The default behavior: Spring AI uses JSON format for tool calling responses
- The emerging question: Can alternative formats like TOON improve performance and reduce token usage?
- The goal of this post: Demonstrate how to configure Spring AI to convert tool responses to different formats

## Background: The TOON Format Debate

### The Claims
Recent articles suggest that using TOON (or other formats) instead of JSON or CSV for tool calling responses can:
- Reduce token size
- Improve LLM performance

Reference: https://github.com/toon-format/toon

### The Counter-Arguments
However, we must be careful with such claims. Other articles suggest that TOON and similar formats may actually reduce LLM performance:
- https://www.improvingagents.com/blog/toon-benchmarks
- https://www.towardsdeeplearning.com/toon-benchmarks-a-critical-analysis-of-different-results-d2a74563adca

### Our Approach
Regardless of the debate, this post demonstrates the technical implementation. You can experiment with different formats and measure performance for your specific use case.

## Solution Overview

Spring AI provides flexibility to convert tool calling responses from the default JSON format to alternative formats like TOON, XML, CSV, or YAML. We'll explore two approaches:

1. **Per-Tool Configuration**: Using `ToolCallResultConverter` for individual tools
2. **Global Configuration**: Using a custom `ToolCallbackProvider` to apply conversion across all tools

## Approach 1: Per-Tool Configuration with ToolCallResultConverter

### Description
Spring AI provides `ToolCallResultConverter` interface that you can implement and register with individual tools using the `@Tool` annotation.

Reference: https://docs.spring.io/spring-ai/reference/api/tools.html#_result_conversion

### Implementation
See example in: `/Users/christiantzolov/Dev/projects/demo/tool-response-format-demo/src/main/java/com/example/trfd/Applicaiton2.java`

Key points:
- Implement `ToolCallResultConverter` interface
- Override the `convert()` method to transform the result
- Register with `@Tool(resultConverter = MyToolCallResultConverter.class)`

Example:
```java
@Tool(description = "Get random titanic passengers", 
      resultConverter = ToonToolCallResultConverter.class)
public List<String> randomTitanicToon(@ToolParam(description = "Number of recipes to return") int count) {
    return TitanicData.getRandomTitanicPassengers(count);
}

public static class ToonToolCallResultConverter implements ToolCallResultConverter {
    private ToolCallResultConverter delegate = new DefaultToolCallResultConverter();
    
    @Override
    public String convert(@Nullable Object result, @Nullable Type returnType) {
        return JToon.encodeJson(this.delegate.convert(result, returnType));
    }
}
```

### Limitations
- Does **not** work for `@McpTools`
- Must be applied to each tool definition individually
- Can become repetitive for projects with many tools

## Approach 2: Global Configuration with Custom ToolCallbackProvider

### Description
A more generic approach is to wrap the `ToolCallback`'s `call()` method and convert the response globally. This leverages Spring AI's `ToolCallbackProvider` to intercept and transform all tool responses.

Reference: https://docs.spring.io/spring-ai/reference/api/tools.html

### Implementation
We extend this concept with a custom `ToolCallbackProvider` that:
1. Wraps the existing `ToolCallbackProvider`
2. Intercepts each `ToolCallback`
3. Converts the response format after the tool executes

See implementations:
- `/Users/christiantzolov/Dev/projects/demo/tool-response-format-demo/src/main/java/com/example/trfd/DelegatorToolCallbackProvider.java`
- `/Users/christiantzolov/Dev/projects/demo/tool-response-format-demo/src/main/java/com/example/trfd/ResponseConverter.java`

Key components:
- `DelegatorToolCallbackProvider`: Wraps the provider and applies format conversion
- `DelegatorToolCallback`: Intercepts individual tool calls
- `ResponseConverter`: Utility class supporting TOON, YAML, XML, CSV formats

### Advantages
- Applies to **all** tools globally (including MCP tools)
- Single configuration point
- Easy to switch formats or disable conversion
- No need to modify individual tool definitions

### How It Works
1. `DelegatorToolCallbackProvider` wraps your existing tool callback provider
2. For each tool callback, it creates a `DelegatorToolCallback` wrapper
3. When a tool is called, the wrapper:
   - Calls the original tool to get JSON response
   - Converts JSON to the desired format using `ResponseConverter`
   - Returns the converted response to the LLM

## Comparison: Approach 1 vs Approach 2

| Aspect | Approach 1 (Per-Tool) | Approach 2 (Global) |
|--------|----------------------|---------------------|
| **Scope** | Individual tools | All tools |
| **MCP Tools Support** | ❌ No | ✅ Yes |
| **Configuration** | Per tool annotation | Single provider |
| **Flexibility** | Different format per tool | Same format for all |
| **Maintenance** | Higher (repeated code) | Lower (centralized) |
| **Use Case** | Specific tools need conversion | Project-wide conversion |

## Supported Formats

The `ResponseConverter` utility class supports conversion from JSON to:
- **TOON**: Tree Object Oriented Notation
- **YAML**: YAML Ain't Markup Language
- **XML**: Extensible Markup Language
- **CSV**: Comma-Separated Values
- **JSON**: JavaScript Object Notation (passthrough)

## Conclusion

Spring AI provides flexible options for converting tool response formats:

1. Use **Approach 1** when you need format conversion for specific tools only
2. Use **Approach 2** when you want consistent format conversion across all tools, including MCP tools

The debate about TOON vs JSON performance continues, but these implementations give you the tools to experiment and measure results for your specific use case.

## Next Steps

- Implement one or both approaches in your Spring AI application
- Run benchmarks comparing different formats
- Measure token usage and LLM performance
- Choose the format that works best for your specific use case

## Code References

All example code is available at:
- `/Users/christiantzolov/Dev/projects/demo/tool-response-format-demo/src/main/java/com/example/trfd/`
  - `Applicaiton2.java` - Approach 1 example
  - `DelegatorToolCallbackProvider.java` - Approach 2 provider
  - `ResponseConverter.java` - Format conversion utility
