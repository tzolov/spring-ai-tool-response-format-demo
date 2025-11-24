# Blog Post Outline: Beyond JSON - Converting Spring AI Tool Response Formats

## 1. Introduction (200-250 words)
### Opening Hook
- Start with the ubiquity of JSON in API communication and tool calling
- Pose the question: "Is JSON always the best format for LLM tool responses?"

### Context Setting
- Spring AI defaults to JSON for tool calling responses
- New formats like TOON claim to offer benefits:
  - Reduced token usage
  - Improved LLM comprehension
  - Better performance
- This creates an interesting technical question for developers

### Article Purpose
- Explore the debate around alternative formats
- Demonstrate practical implementation in Spring AI
- Provide two different approaches for format conversion
- Enable readers to experiment and measure for themselves

### What Readers Will Learn
- Two methods to convert Spring AI tool responses
- When to use each approach
- Code examples and implementation details
- How to support TOON, XML, CSV, YAML formats

---

## 2. Background: Understanding the TOON Format Debate (300-400 words)

### What is TOON?
- Tree Object Oriented Notation
- Brief explanation of format characteristics
- Link to: https://github.com/toon-format/toon

### The Performance Claims
- Articles suggesting TOON advantages:
  - Reduced token consumption
  - Better LLM performance
  - More efficient encoding
- Why this matters for production systems (cost, latency)

### The Counter-Evidence
- Critical analysis from:
  - https://www.improvingagents.com/blog/toon-benchmarks
  - https://www.towardsdeeplearning.com/toon-benchmarks-a-critical-analysis-of-different-results-d2a74563adca
- Key points from counter-arguments:
  - Benchmark methodology questions
  - Performance may vary by model
  - Context-dependent results

### Our Pragmatic Stance
- The debate continues in the research community
- Value in having the flexibility to experiment
- Importance of measuring in your specific context
- This article provides the implementation tools, not performance recommendations

---

## 3. Spring AI Tool Calling Overview (200-250 words)

### How Tool Calling Works in Spring AI
- Brief overview of the tool calling flow
- Role of `ToolCallback` interface
- Default JSON serialization process
- Where format conversion fits in the pipeline

### The Conversion Points
- Two places to intercept and convert:
  1. **Result level**: After tool execution, before serialization
  2. **Response level**: After JSON serialization, before returning to LLM

### Why Multiple Approaches Matter
- Different use cases require different solutions
- Trade-offs between granularity and convenience
- Compatibility considerations (MCP tools)

---

## 4. Approach 1: Per-Tool Configuration (400-500 words)

### Overview
- Using `ToolCallResultConverter` interface
- Applied at the individual tool level
- Fine-grained control per tool

### Implementation Details

#### Step 1: Implement ToolCallResultConverter
```java
public static class ToonToolCallResultConverter implements ToolCallResultConverter {
    private ToolCallResultConverter delegate = new DefaultToolCallResultConverter();
    
    @Override
    public String convert(@Nullable Object result, @Nullable Type returnType) {
        // First convert to JSON using default converter
        String json = this.delegate.convert(result, returnType);
        // Then convert JSON to TOON
        return JToon.encodeJson(json);
    }
}
```
**Explanation:**
- Delegate pattern to reuse default JSON conversion
- Convert JSON → TOON as second step
- Clean separation of concerns

#### Step 2: Register with @Tool Annotation
```java
@Tool(description = "Get random titanic passengers", 
      resultConverter = ToonToolCallResultConverter.class)
public List<String> randomTitanicToon(
    @ToolParam(description = "Number of records to return") int count) {
    return TitanicData.getRandomTitanicPassengers(count);
}
```

**Key points:**
- `resultConverter` parameter on `@Tool` annotation
- Applies only to this specific tool
- No impact on other tools

### Complete Example
- Show full code from `Applicaiton2.java`
- Walk through execution flow
- What happens when tool is called

### Advantages
- ✅ Explicit per-tool control
- ✅ Mix formats across different tools
- ✅ Easy to understand and debug
- ✅ No global configuration needed

### Limitations
- ❌ Repetitive for many tools
- ❌ Doesn't work with MCP tools (`@McpTools`)
- ❌ Must update each tool individually
- ❌ More maintenance overhead

### When to Use This Approach
- Small number of tools need conversion
- Different tools need different formats
- Want explicit control over each tool
- Not using MCP tools

---

## 5. Approach 2: Global Configuration with Custom ToolCallbackProvider (600-700 words)

### Overview
- Intercept all tool responses at the provider level
- Single configuration point for entire application
- Works with all tool types including MCP

### Architecture
```
Original ToolCallbackProvider
    ↓ wrapped by
DelegatorToolCallbackProvider
    ↓ creates
DelegatorToolCallback (for each tool)
    ↓ intercepts
call() method
    ↓ converts
JSON → Target Format
```

### Implementation Details

#### Component 1: DelegatorToolCallbackProvider
```java
public class DelegatorToolCallbackProvider implements ToolCallbackProvider {
    private final ToolCallbackProvider delegate;
    private final ResponseConverter.Format format;
    
    @Override
    public ToolCallback[] getToolCallbacks() {
        return Stream.of(this.delegate.getToolCallbacks())
            .map(callback -> new DelegatorToolCallback(callback, this.format))
            .toArray(ToolCallback[]::new);
    }
}
```

**What it does:**
- Wraps existing `ToolCallbackProvider`
- Takes desired format as parameter
- Creates wrapped callbacks for each tool

#### Component 2: DelegatorToolCallback
```java
public static class DelegatorToolCallback implements ToolCallback {
    private final ToolCallback delegate;
    private final ResponseConverter.Format format;
    
    @Override
    public String call(String toolInput) {
        // Call original tool
        String jsonResponse = this.delegate.call(toolInput);
        // Convert to target format
        return ResponseConverter.convert(jsonResponse, this.format);
    }
}
```

**What it does:**
- Wraps individual `ToolCallback`
- Intercepts `call()` method
- Converts JSON response to target format

#### Component 3: ResponseConverter Utility
```java
public enum Format {
    TOON, YAML, XML, CSV, JSON
}

public static String convert(String json, Format format) {
    switch (format) {
        case TOON: return jsonToToon(json);
        case YAML: return jsonToYaml(json);
        case XML: return jsonToXml(json);
        case CSV: return jsonToCsv(json);
        case JSON: return json;
    }
}
```

**Format conversions:**
- **TOON**: Uses JToon library
- **YAML**: Jackson YAMLMapper
- **XML**: Jackson XmlMapper (with array handling)
- **CSV**: Jackson CsvMapper (with schema building)
- **JSON**: Passthrough (no conversion)

#### Step-by-Step Configuration

**Step 1: Create the wrapped provider**
```java
var provider = new DelegatorToolCallbackProvider(
    toolCallbackProvider, 
    ResponseConverter.Format.TOON
);
```

**Step 2: Configure ChatClient**
```java
var chatClient = chatClientBuilder
    .defaultToolCallbacks(provider) // Use wrapped provider
    .defaultAdvisors(ToolCallAdvisor.builder().build())
    .build();
```

**Step 3: Use normally**
```java
var response = chatClient
    .prompt("Please show me 10 Titanic passengers?")
    .call()
    .chatResponse();
```

### Complete Example
- Show full code from `Applicaiton.java`
- Include the custom logging advisor
- Demonstrate actual TOON output

### How It Works: Execution Flow
1. ChatClient receives user prompt
2. LLM decides to call tool
3. `DelegatorToolCallback.call()` is invoked
4. Original tool executes → returns data
5. Spring AI converts to JSON
6. `ResponseConverter.convert()` transforms JSON → TOON
7. TOON response sent to LLM
8. LLM processes TOON and generates final response

### Advantages
- ✅ **Global**: Applies to all tools automatically
- ✅ **MCP Support**: Works with `@McpTools`
- ✅ **Single point**: Change format in one place
- ✅ **Maintainable**: No tool-level modifications needed
- ✅ **Flexible**: Easy to switch formats or disable
- ✅ **Extensible**: Add new formats easily

### When to Use This Approach
- Multiple tools in application
- Using MCP tools
- Want consistent format across all tools
- Need easy format switching (dev/prod)
- Building reusable configuration

---

## 6. Format Conversion Deep Dive (400-500 words)

### Supported Formats Overview

#### TOON (Tree Object Oriented Notation)
- Purpose: Optimized for LLM parsing
- Implementation: `JToon.encodeJson(jsonString)`
- Use case: When experimenting with performance
- Example output:
```
<root>
  <passengers>
    <item name="John Smith" age=32 class=1>
    <item name="Mary Johnson" age=28 class=2>
  </passengers>
</root>
```

#### YAML
- Purpose: Human-readable, hierarchical
- Implementation: Jackson YAMLMapper
- Use case: When readability is important
- Example output:
```yaml
passengers:
  - name: John Smith
    age: 32
    class: 1
  - name: Mary Johnson
    age: 28
    class: 2
```

#### XML
- Purpose: Structured, widely supported
- Implementation: Jackson XmlMapper
- Special handling: Arrays wrapped in `<root>` element
- Example output:
```xml
<root>
  <passengers>
    <name>John Smith</name>
    <age>32</age>
    <class>1</class>
  </passengers>
</root>
```

#### CSV
- Purpose: Tabular data, compact
- Implementation: Jackson CsvMapper with dynamic schema
- Limitation: Best for flat/homogeneous data
- Example output:
```csv
name,age,class
John Smith,32,1
Mary Johnson,28,2
```



---

## 7. Comparison & Decision Guide (300-400 words)

### Side-by-Side Comparison

| Aspect | Approach 1: Per-Tool | Approach 2: Global |
|--------|---------------------|-------------------|
| **Scope** | Individual tools | All tools |
| **Configuration** | `@Tool(resultConverter=...)` | Wrap `ToolCallbackProvider` |
| **MCP Support** | ❌ No | ✅ Yes |
| **Flexibility** | Different format per tool | Same format globally |
| **Code Changes** | Modify each tool | Single configuration |
| **Maintenance** | High (repeated code) | Low (centralized) |
| **Testing** | Test each tool | Test once |
| **Format Switching** | Update multiple places | Change one parameter |
| **Best For** | 2-3 specific tools | 10+ tools or MCP |


---

## 8. Practical Considerations (300-400 words)

### Performance Testing
- **Token counting**: Compare actual token usage
- **Latency**: Measure conversion overhead
- **Quality**: Test LLM comprehension with different formats
- **Tools**: Use OpenAI tiktoken or similar

### Logging & Debugging
- Custom advisor to log tool responses:
```java
@Override
public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
    request.prompt().getInstructions()
        .stream()
        .filter(m -> m.getMessageType() == MessageType.TOOL)
        .map(m -> (ToolResponseMessage) m)
        .flatMap(m -> m.getResponses().stream())
        .forEach(r -> log.info("Tool Response: {}", r.responseData()));
    return request;
}
```

### Environment-Specific Configuration
```java
@Bean
public DelegatorToolCallbackProvider toolCallbackProvider(
        ToolCallbackProvider provider,
        @Value("${spring.ai.tool.response.format:JSON}") String format) {
    return new DelegatorToolCallbackProvider(
        provider, 
        ResponseConverter.Format.valueOf(format)
    );
}
```


### Production Considerations
- **Start with JSON** (proven, safe)
- **Test in development** with alternative formats
- **Measure real metrics** before production switch
- **A/B testing**: Compare formats with real traffic
- **Monitor token costs**: Track actual savings

---

## 9. Working Example & Demo (200-300 words)

### The Titanic Passenger Example

**Tool Definition:**
```java
@Tool(description = "Get titanic passengers")
public List<String> randomTitanicToon(
    @ToolParam(description = "Number of records to return") int count) {
    return TitanicData.getTitanicPassengersInRange(30, count);
}
```

**User Query:**
```
"Please show me 10 Titanic passengers?"
```

**JSON Response (Default):**
```json
["Passenger 1", "Passenger 2", ...]
```

**TOON Response (Converted):**
```
<array>
  <item>Passenger 1</item>
  <item>Passenger 2</item>
  ...
</array>
```

### Running the Example
```bash
# Clone repository
git clone [repo-url]

# Navigate to project
cd tool-response-format-demo

# Run with JSON (default)
./mvnw spring-boot:run

# Run with TOON
./mvnw spring-boot:run -Dspring.ai.tool.response.format=TOON

# Run with YAML
./mvnw spring-boot:run -Dspring.ai.tool.response.format=YAML
```

### Expected Output
- Show actual console output
- Compare token counts
- Show LLM final response

---

## 10. Best Practices & Recommendations (300-350 words)

### Testing Strategy
1. **Unit Tests**: Test converters independently
2. **Integration Tests**: Test full tool calling flow
3. **Format Validation**: Ensure output is valid for each format
4. **LLM Tests**: Verify LLM can parse responses correctly

### Code Organization
```
src/main/java/com/yourapp/
├── config/
│   └── ToolCallbackConfig.java      # Provider configuration
├── converter/
│   ├── ResponseConverter.java       # Format conversion logic
│   └── FormatType.java              # Format enum
└── provider/
    ├── DelegatorToolCallbackProvider.java
    └── DelegatorToolCallback.java
```

### Documentation
- Document which format your tools use
- Add comments explaining conversion rationale
- Include examples in tool descriptions
- Update API docs with format information

### Monitoring
- Track conversion errors
- Monitor token usage by format
- Measure LLM response quality
- Log format selection decisions

### Common Pitfalls to Avoid
1. ❌ **Don't** assume TOON is always better
2. ❌ **Don't** forget to test with your specific model
3. ❌ **Don't** convert complex nested structures to CSV
4. ❌ **Don't** skip error handling in converters
5. ✅ **Do** measure before production deployment
6. ✅ **Do** provide fallback to JSON
7. ✅ **Do** log conversion metrics

---

## 11. Conclusion (200-250 words)

### Summary of Key Points
- Spring AI provides flexibility for tool response formats
- Two approaches available:
  - **Approach 1**: Per-tool with `ToolCallResultConverter`
  - **Approach 2**: Global with `DelegatorToolCallbackProvider`
- Multiple formats supported: TOON, YAML, XML, CSV, JSON
- The performance debate continues—measure in your context

### Our Recommendation
1. **Start with JSON** (battle-tested, reliable)
2. **Implement Approach 2** if you want flexibility
3. **Test with TOON** in development
4. **Measure actual results** with your model and data
5. **Deploy based on evidence**, not hype

### The Bigger Picture
- Format conversion is just one optimization
- Consider: prompt engineering, model selection, caching
- Holistic approach to LLM performance
- Keep measuring and iterating

### Call to Action
- Try the example code
- Experiment with different formats
- Share your results with the community
- Contribute to the format performance discussion

### Resources
- Example code: [GitHub repository]
- Spring AI docs: https://docs.spring.io/spring-ai/reference/
- TOON format: https://github.com/toon-format/toon
- Critical analysis: [benchmark articles]

---

## Word Count Target
- Total: 3,500-4,000 words
- Technical depth with practical examples
- Code snippets throughout
- Real-world considerations

## Visual Elements to Include
1. Architecture diagram (Approach 2 flow)
2. Comparison table (Approach 1 vs 2)
3. Format example outputs side-by-side
4. Decision tree diagram
5. Code structure diagram

## Code Repository Structure
```
tool-response-format-demo/
├── README.md
├── BLOG_INSTRUCTIONS.md
├── BLOG_OUTLINE.md
├── pom.xml
└── src/main/java/com/example/trfd/
    ├── Applicaiton.java          # Approach 2 example
    ├── Applicaiton2.java         # Approach 1 example
    ├── DelegatorToolCallbackProvider.java
    ├── ResponseConverter.java
    └── TitanicData.java          # Sample data
