# High-Performance Log Fingerprinter
## Log Normalization Microservice using Deterministic Lexical Analysis (DFA)

### The Engineering Problem

In large-scale distributed systems (such as Netflix, Uber, or Steam), logs are not just text; they are massive data streams. A recurring error can generate millions of log lines, varying only in metadata such as IPs, Timestamps, and UUIDs.

For observability tools (like Sentry or Datadog) to work, we need to group these errors. The challenge is: **How to transform millions of variable strings into a single signature ("Fingerprint") without compromising performance?**

---

### The Naive Approach (The Bottleneck)

Most implementations use standard **Regular Expressions (Regex)**.

* **Problem:** Regex engines (NFA) suffer from *backtracking*. In complex logs (nested JSON, UUIDs), CPU cost grows exponentially or aggressively linearly.
* **Cost:** To process 1 million logs/sec, you need a huge cluster just to parse Strings.

---

### The Solution: Deterministic Finite Automata (DFA)

Instead of using Regex, this project implements a **Lexical Scanner using JFlex**.

#### Why JFlex?

JFlex generates a state machine (DFA) compiled in Java.

1.  **Single Pass Scanning:** JFlex reads the character stream only once. There is no "backtracking". If the character matches the rule, it advances.
2.  **Real O(n):** Complexity is linear relative to log size, regardless of pattern complexity (IPs, UUIDs).
3.  **Low Overhead:** Uses fixed buffers and avoids excessive creation of temporary Strings on the Heap.

---

### Benchmark: JFlex vs Java Regex

To prove the thesis, I implemented an internal benchmark comparing the generated Lexer against `java.util.regex.Pattern` (pre-compiled and static) processing complex JSON logs.

**Scenario:** Logs simulating microservice transactions containing UUIDs, IPv4, and JSON Payloads.

| Technology | Method | Average Time (µs) | Speedup |
| :--- | :--- | :--- | :--- |
| **JFlex (DFA)** | Lexer / Scanner | **~15.1 µs** | **🚀 2.26x Faster** |
| Java Regex (NFA) | replaceAll Sequential | ~34.3 µs | Baseline |

> **Result:** JFlex delivered more than double the performance. At scale, this means cutting log processing infrastructure by half.

---

## Critical Analysis: When NOT to use JFlex?

Despite superior performance at scale, Finite Automata are not "silver bullets". Stress tests revealed important *trade-offs*:

* **Allocation Cost (Overhead):** JFlex allocates internal buffers (standardized at 16KB, optimized in this project to 4KB) to process streams. For very short (< 100 bytes) or simple logs, the cost of instantiating the Lexer (`new LogLexer()`) can be higher than the scanning time.
* **Maintenance Complexity:** Introducing a code compilation step (`.flex` -> `.java`) adds complexity to the build and requires knowledge of compiler theory.

### The "Truck vs Bicycle" Analogy

> **Regex (Bicycle)**
> Ideal for short distances. `java.util.regex` is highly optimized by the JVM for small strings. It's faster to start, but gets tired over long distances.

> **JFlex (Truck)**
> Has a "startup" cost (memory allocation), but once moving, processes massive and complex loads (nested JSONs, Gigabytes of text) without losing speed.

### Verdict

* **Use JFlex** when you have high throughput (thousands of logs/s) and complex structures.
* **Use Regex** for simple validations or low volume.

---

### System Architecture

The project simulates a real data ingestion pipeline, fully containerized.

![1-0_system_arc.png](assets/1-0_system_arc.png)