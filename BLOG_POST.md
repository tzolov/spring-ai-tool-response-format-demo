# Beyond JSON: Converting Spring AI Tool Response Formats to TOON, XML, CSV, and YAML

JSON is the default format for LLM tool responses, but recent discussions around alternative formats like [TOON](https://github.com/toon-format/toon) claim potential benefits in token efficiency and performance. While the debate continues—with [critical analyses](https://www.improvingagents.com/blog/toon-benchmarks) pointing to [context-dependent results](https://www.towardsdeeplearning.com/toon-benchmarks-a-critical-analysis-of-different-results-d2a74563adca)—the real question is: how do you experiment with these formats in your own Spring AI applications?

This article takes a pragmatic approach. Instead of making performance claims, we demonstrate **how** to configure Spring AI to convert tool responses between JSON, TOON, XML, CSV, and YAML. You'll learn two implementation approaches, enabling you to decide what works best for your specific use case.

## Spring AI Tool Calling: A Quick Overview

Let's briefly review how [Tool Calling works in Spring AI](https://docs.spring.io/spring-ai/reference/api/tools.html#_overview).

<img style="display: block; margin: 5px auto; padding: 10px;" src="https://docs.spring.io/spring-ai/reference/_images/tools/tool-calling-01.jpg" width="400"  align="right"/>

When an LLM decides to call a tool:

1. The LLM generates a tool call request with parameters
2. Spring AI invokes the corresponding Java method
3. The method returns a result (typically a Java object)
4. Spring AI serializes this result to JSON
5. The JSON response is sent back to the LLM
6. The LLM processes the response and generates its final answer

The `ToolCallback` interface is at the heart of this process. Each tool is wrapped in a `ToolCallback` that handles the serialization and execution logic.

We can intercept and convert the response format at two key points:

1. **Result level**: After the tool executes but before JSON serialization (Approach 1)
2. **Response level**: After JSON serialization, transforming JSON to another format (Approach 2)

Both approaches have their merits, and the choice depends on your specific requirements. Let's explore each in detail.

## Approach 1: Per-Tool Configuration

Use Spring AI's [ToolCallResultConverter](https://docs.spring.io/spring-ai/reference/api/tools.html#_result_conversion) interface for fine-grained control over individual tool formats.

**Implementation:**

```java
public static class ToonToolCallResultConverter implements ToolCallResultConverter {
    private ToolCallResultConverter delegate = new DefaultToolCallResultConverter();
    
    @Override
    public String convert(@Nullable Object result, @Nullable Type returnType) {
        // First convert to JSON using the default converter
        String json = this.delegate.convert(result, returnType);
        // Then convert JSON to TOON
        return JToon.encodeJson(json);
    }
}
```

Uses the **delegate pattern** to reuse default JSON conversion, then converts to TOON.

**Register with @Tool:**

```java
@Tool(description = "Get random titanic passengers", 
      resultConverter = ToonToolCallResultConverter.class)
public List<String> randomTitanicToon(
    @ToolParam(description = "Number of records to return") int count) {
    return TitanicData.getRandomTitanicPassengers(count);
}
```

Alternatively, use `FunctionToolCallback` or `MethodToolCallback` builder's `.toolCallResultConverter()` method when creating callbacks programmatically.

**Execution flow:** Tool executes → Default converter creates JSON → TOON converter transforms JSON → LLM receives TOON response.

**Limitations:**

- ❌ **Repetitive**: Must implement and register for each tool needing conversion
- ❌ **MCP incompatible**: Doesn't work with `@McpTools` (Model Context Protocol tools)
- ❌ **Maintenance overhead**: Changes require updating multiple tool definitions
- ❌ **Scaling issues**: Becomes cumbersome with many tools


## Approach 2: Global Configuration

Apply format conversion globally using a custom `ToolCallbackProvider` that wraps existing providers with delegator pattern:

```
Original ToolCallbackProvider
    ↓ wrapped by
DelegatorToolCallbackProvider
    ↓ creates wrapped callbacks
DelegatorToolCallback (for each tool)
    ↓ intercepts call() method
    ↓ converts response
JSON → Target Format (TOON/XML/CSV/YAML)
```

This design allows us to inject conversion logic without modifying existing tool implementations.

#### Component 1: DelegatorToolCallbackProvider

```java
public class DelegatorToolCallbackProvider implements ToolCallbackProvider {
    private final ToolCallbackProvider delegate;
    private final ResponseConverter.Format format;
    
    public DelegatorToolCallbackProvider(ToolCallbackProvider delegate, 
                                         ResponseConverter.Format format) {
        this.delegate = delegate;
        this.format = format;
    }
    
    @Override
    public ToolCallback[] getToolCallbacks() {
        return Stream.of(this.delegate.getToolCallbacks())
            .map(callback -> new DelegatorToolCallback(callback, this.format))
            .toArray(ToolCallback[]::new);
    }
}
```

This provider wraps an existing `ToolCallbackProvider` and creates a `DelegatorToolCallback` wrapper for each tool callback. The format parameter specifies which format to convert to.


#### Component 2: DelegatorToolCallback

```java
public static class DelegatorToolCallback implements ToolCallback {
    private final ToolCallback delegate;
    private final ResponseConverter.Format format;
    
    public DelegatorToolCallback(ToolCallback delegate, 
                                ResponseConverter.Format format) {
        this.delegate = delegate;
        this.format = format;
    }
    
    @Override
    public ToolDefinition getToolDefinition() {
        return this.delegate.getToolDefinition();
    }
    
    @Override
    public String call(String toolInput) {
        // Call the original tool to get JSON response
        String jsonResponse = this.delegate.call(toolInput);
        // Convert to target format
        return ResponseConverter.convert(jsonResponse, this.format);
    }
}
```

The callback wrapper intercepts the `call()` method, allowing the original tool to execute normally, then converts its JSON response to the desired format.


#### Component 3: ResponseConverter Utility

```java
public class ResponseConverter {
    
    public enum Format {
        TOON, YAML, XML, CSV, JSON
    }
    
    public static String convert(String json, Format format) {
        switch (format) {
            case TOON: return jsonToToon(json);
            case YAML: return jsonToYaml(toJsonNode(json));
            case XML: return jsonToXml(toJsonNode(json));
            case CSV: return jsonToCsv(toJsonNode(json));
            case JSON: return json;
        }
        throw new IllegalStateException("Unsupported format: " + format);
    }
    
    private static String jsonToToon(String jsonString) {...}
    private static String jsonToYaml(JsonNode jsonNode) {...}    
    private static String jsonToXml(JsonNode jsonNode) {...}
    private static String jsonToCsv(JsonNode jsonNode) {...}
}
```

The [ResponseConverter]() provides conversion methods for each supported format, handling the specific requirements of each (like wrapping arrays for XML or building dynamic schemas for CSV).

**Configuration example:**

```java
@SpringBootApplication
public class Applicaiton {
    
    public static void main(String[] args) {
        SpringApplication.run(Applicaiton.class, args);
    }
    
    @Bean
    CommandLineRunner commandLineRunner(ChatClient.Builder chatClientBuilder,
                                       ToolCallbackProvider toolCallbackProvider) {
        
        // Wrap the provider with format conversion
        var provider = new DelegatorToolCallbackProvider(
            toolCallbackProvider, 
            ResponseConverter.Format.TOON
        );
        
        // Configure ChatClient with the wrapped provider
        var chatClient = chatClientBuilder
            .defaultToolCallbacks(provider)
            .build();
        
        return args -> {
            var response = chatClient
                .prompt("Please show me 10 Titanic passengers?")
                .call()
                .chatResponse();
            
            System.out.println(String.format("""
                RESPONSE: %s
                USAGE: %s
                """, 
                response.getResult().getOutput().getText(), 
                response.getMetadata().getUsage()));
        };
    }
    
    @Bean
    MethodToolCallbackProvider methodToolCallbackProvider() {
        return MethodToolCallbackProvider.builder()
            .toolObjects(new MyTools())
            .build();
    }
    
    static class MyTools {
        @Tool(description = "Get titanic passengers")
        public List<String> randomTitanicToon(
            @ToolParam(description = "Number of records to return") int count) {
            return TitanicData.getTitanicPassengersInRange(30, count);
        }
    }
}
```

**Execution flow:** User prompt → LLM calls tool → Wrapper intercepts → Tool executes → JSON created → Format converter transforms → LLM receives converted response.

The [Applicaiton]() example leverages the ToolCallAdvisor (e.g. moving the tool execution as part of the Advisor chain) and a custom looging advisor `MyLogAdvisor` that helps to see the actual tool responses in different formats.
This advisor will print out the tool responses, allowing you to see the target format output.


**Advantages:**

- ✅ **Global application**: Automatically applies to all tools
- ✅ **MCP support**: Works seamlessly with `@McpTools`
- ✅ **Single configuration point**: Change format in one place
- ✅ **Maintainable**: No per-tool modifications needed
- ✅ **Flexible**: Easy to switch formats or disable conversion
- ✅ **Extensible**: Add new formats without touching tool code


## Format Conversion Details

Let's examine each supported format and see what the output looks like.

<div style="font-size: 0.8em;">

### JSON (default)

```json
[{"PassengerId":"31","Survived":"0","Pclass":"1","Name":"Uruchurtu, Don. Manuel E","Sex":"male","Age":40,"SibSp":"0","Parch":"0","Ticket":"PC 17601","Fare":27.7208,"Cabin":null,"Embarked":"C"},
{"PassengerId":"32","Survived":"1","Pclass":"1","Name":"Spencer, Mrs. William Augustus (Marie Eugenie)","Sex":"female","Age":null,"SibSp":"1","Parch":"0","Ticket":"PC 17569","Fare":146.5208,"Cabin":"B78","Embarked":"C"},
{"PassengerId":"33","Survived":"1","Pclass":"3","Name":"Glynn, Miss. Mary Agatha","Sex":"female","Age":null,"SibSp":"0","Parch":"0","Ticket":"335677","Fare":7.75,"Cabin":null,"Embarked":"Q"},
{"PassengerId":"34","Survived":"0","Pclass":"2","Name":"Wheadon, Mr. Edward H","Sex":"male","Age":66,"SibSp":"0","Parch":"0","Ticket":"C.A. 24579","Fare":10.5,"Cabin":null,"Embarked":"S"},
{"PassengerId":"35","Survived":"0","Pclass":"1","Name":"Meyer, Mr. Edgar Joseph","Sex":"male","Age":28,"SibSp":"1","Parch":"0","Ticket":"PC 17604","Fare":82.1708,"Cabin":null,"Embarked":"C"}]  
```

### TOON

```toon
[5]{PassengerId,Survived,Pclass,Name,Sex,Age,SibSp,Parch,Ticket,Fare,Cabin,Embarked}:
  "31","0","1","Uruchurtu, Don. Manuel E",male,40,"0","0",PC 17601,27.7208,null,C
  "32","1","1","Spencer, Mrs. William Augustus (Marie Eugenie)",female,null,"1","0",PC 17569,146.5208,B78,C
  "33","1","3","Glynn, Miss. Mary Agatha",female,null,"0","0","335677",7.75,null,Q
  "34","0","2","Wheadon, Mr. Edward H",male,66,"0","0",C.A. 24579,10.5,null,S
  "35","0","1","Meyer, Mr. Edgar Joseph",male,28,"1","0",PC 17604,82.1708,null,C
```

### XML 

```xml

<ObjectNode>
<root><PassengerId>31</PassengerId><Survived>0</Survived><Pclass>1</Pclass><Name>Uruchurtu, Don. Manuel E</Name><Sex>male</Sex><Age>40</Age><SibSp>0</SibSp><Parch>0</Parch><Ticket>PC 17601</Ticket><Fare>27.7208</Fare><Cabin/><Embarked>C</Embarked></root>
<root><PassengerId>32</PassengerId><Survived>1</Survived><Pclass>1</Pclass><Name>Spencer, Mrs. William Augustus (Marie Eugenie)</Name><Sex>female</Sex><Age/><SibSp>1</SibSp><Parch>0</Parch><Ticket>PC 17569</Ticket><Fare>146.5208</Fare><Cabin>B78</Cabin><Embarked>C</Embarked></root>
<root><PassengerId>33</PassengerId><Survived>1</Survived><Pclass>3</Pclass><Name>Glynn, Miss. Mary Agatha</Name><Sex>female</Sex><Age/><SibSp>0</SibSp><Parch>0</Parch><Ticket>335677</Ticket><Fare>7.75</Fare><Cabin/><Embarked>Q</Embarked></root>
<root><PassengerId>34</PassengerId><Survived>0</Survived><Pclass>2</Pclass><Name>Wheadon, Mr. Edward H</Name><Sex>male</Sex><Age>66</Age><SibSp>0</SibSp><Parch>0</Parch><Ticket>C.A. 24579</Ticket><Fare>10.5</Fare><Cabin/><Embarked>S</Embarked></root>
<root><PassengerId>35</PassengerId><Survived>0</Survived><Pclass>1</Pclass><Name>Meyer, Mr. Edgar Joseph</Name><Sex>male</Sex><Age>28</Age><SibSp>1</SibSp><Parch>0</Parch><Ticket>PC 17604</Ticket><Fare>82.1708</Fare><Cabin/><Embarked>C</Embarked></root>
</ObjectNode>
```

### YAML 

```yaml
---
- PassengerId: "31"
  Survived: "0"
  Pclass: "1"
  Name: "Uruchurtu, Don. Manuel E"
  Sex: "male"
  Age: 40
  SibSp: "0"
  Parch: "0"
  Ticket: "PC 17601"
  Fare: 27.7208
  Cabin: null
  Embarked: "C"
...
- PassengerId: "35"
  Survived: "0"
  Pclass: "1"
  Name: "Meyer, Mr. Edgar Joseph"
  Sex: "male"
  Age: 28
  SibSp: "1"
  Parch: "0"
  Ticket: "PC 17604"
  Fare: 82.1708
  Cabin: null
  Embarked: "C"
```

### CSV

```csv
PassengerId,Survived,Pclass,Name,Sex,Age,SibSp,Parch,Ticket,Fare,Cabin,Embarked
31,0,1,"Uruchurtu, Don. Manuel E",male,40,0,0,"PC 17601",27.7208,,C
32,1,1,"Spencer, Mrs. William Augustus (Marie Eugenie)",female,,1,0,"PC 17569",146.5208,B78,C
33,1,3,"Glynn, Miss. Mary Agatha",female,,0,0,335677,7.75,,Q
34,0,2,"Wheadon, Mr. Edward H",male,66,0,0,"C.A. 24579",10.5,,S
35,0,1,"Meyer, Mr. Edgar Joseph",male,28,1,0,"PC 17604",82.1708,,C
```
</div>

### Token Usage

Here is the tokens usage estimates per each format

| Format    | Prompt Tokens | Completion Tokens | Total Tokens |
| --------- | ------------- | ----------------- | ------------ |
| CSV       | 293           |522                |815           |
| TOON      | 308           |538                |846           |
| JSON      | 447           |545                |992           |
| YAML      | 548           |380                |928           |
| XML       | 599           |572                |1171          |

## Best Practices and Recommendations

- ✅ **Start with JSON**: It's proven, safe, and universally understood
- ❌ **Don't assume** TOON is always better - measure in your context and model response qulality 
- ❌ **Don't try** to convert complex nested structures to CSV or TOON
- ❌ **Don't skip** error handling in converters
- ✅ **Do provide** a fallback to JSON if conversion fails
- ✅ **Do log** conversion metrics for monitoring

## Conclusion

Spring AI provides excellent flexibility for experimenting with tool response formats. We've explored two approaches:

1. **Approach 1** (Per-tool with `ToolCallResultConverter`): Best for selective conversion of individual tools
2. **Approach 2** (Global with `DelegatorToolCallbackProvider`): Best for consistent format conversion across all tools, including MCP tools

Both approaches can support multiple formats: TOON, YAML, XML, CSV, and JSON.


### Try It Yourself

The complete example code is available on GitHub. Clone it, experiment with different formats, and share your findings with the community. The AI field advances through open collaboration and shared knowledge.

Whether TOON or another alternative format proves beneficial will likely depend on many factors specific to your application. By implementing the approaches shown in this article, you'll have the flexibility to experiment and choose what works best for your needs.

---

## Resources

- **Example Code**: [GitHub Repository](https://github.com/your-org/tool-response-format-demo)
- **Spring AI Documentation**: [https://docs.spring.io/spring-ai/reference/](https://docs.spring.io/spring-ai/reference/)
- **TOON Format**: [https://github.com/toon-format/toon](https://github.com/toon-format/toon)
- **Critical Analysis**: 
  - [https://www.improvingagents.com/blog/toon-benchmarks](https://www.improvingagents.com/blog/toon-benchmarks)
  - [https://www.towardsdeeplearning.com/toon-benchmarks-a-critical-analysis-of-different-results-d2a74563adca](https://www.towardsdeeplearning.com/toon-benchmarks-a-critical-analysis-of-different-results-d2a74563adca)
