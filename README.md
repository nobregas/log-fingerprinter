# High-Performance Log Fingerprinter
## Microsserviço de Normalização de Logs utilizando Análise Léxica Determinística (DFA)

### O Problema de Engenharia

Em sistemas distribuídos de larga escala (como Netflix, Uber ou Steam), logs não são apenas texto; são fluxos massivos de dados. Um erro recorrente pode gerar milhões de linhas de log, variando apenas metadados como IPs, Timestamps e UUIDs.

Para ferramentas de observabilidade (como Sentry ou Datadog) funcionarem, precisamos agrupar esses erros. O desafio é: **Como transformar milhões de strings variáveis em uma única assinatura ("Fingerprint") sem comprometer a performance?**

---

### A Abordagem Ingênua (O Gargalo)

A maioria das implementações utiliza **Expressões Regulares (Regex)** padrão.

* **Problema:** Regex engines (NFA) sofrem com *backtracking*. Em logs complexos (JSON aninhado, UUIDs), o custo de CPU cresce exponencialmente ou linearmente de forma agressiva.
* **Custo:** Para processar 1 milhão de logs/seg, você precisa de um cluster enorme apenas para fazer o parse de Strings.

---

### A Solução: Autômatos Finitos Determinísticos (DFA)

Ao invés de usar Regex, este projeto implementa um **Scanner Léxico utilizando JFlex**.

#### Por que JFlex?

O JFlex gera uma máquina de estados (DFA) compilada em Java.

1.  **Single Pass Scanning:** O JFlex lê o stream de caracteres uma única vez. Não existe "voltar atrás" (backtracking). Se o caractere bate com a regra, ele avança.
2.  **O(n) Real:** A complexidade é linear em relação ao tamanho do log, independente da complexidade dos padrões (IPs, UUIDs).
3.  **Low Overhead:** Utiliza buffers fixos e evita a criação excessiva de Strings temporárias na Heap.

---

### Benchmark: JFlex vs Java Regex

Para provar a tese, implementei um benchmark interno comparando o Lexer gerado contra o `java.util.regex.Pattern` (pré-compilado e estático) processando logs JSON complexos.

**Cenário:** Logs simulando transações de microserviços contendo UUIDs, IPv4 e Payloads JSON.

| Tecnologia | Método | Tempo Médio (µs) | Speedup |
| :--- | :--- | :--- | :--- |
| **JFlex (DFA)** | Lexer / Scanner | **~15.1 µs** | **🚀 2.26x Mais Rápido** |
| Java Regex (NFA) | replaceAll Sequencial | ~34.3 µs | Baseline |

> **Resultado:** O JFlex entregou mais que o dobro de performance. Em escala, isso significa reduzir a infraestrutura de processamento de logs pela metade.

---

## Análise Crítica: Quando NÃO usar JFlex?

Apesar da performance superior em escala, Autômatos Finitos não são "balas de prata". Os testes de estresse revelaram *trade-offs* importantes:

* **Custo de Alocação (Overhead):** O JFlex aloca buffers internos (padronizados em 16KB, otimizados neste projeto para 4KB) para processar streams. Para logs muito curtos (< 100 bytes) ou simples, o custo de instanciar o Lexer (`new LogLexer()`) pode ser maior que o tempo de varredura.
* **Complexidade de Manutenção:** Introduzir uma etapa de compilação de código (`.flex` -> `.java`) adiciona complexidade ao build e requer conhecimento de teoria de compiladores.

### A Analogia "Caminhão vs Bicicleta"

> **Regex (Bicicleta)**
> Ideal para distâncias curtas. O `java.util.regex` é altamente otimizado pela JVM para strings pequenas. É mais rápido iniciar, mas cansa em longas distâncias.

> **JFlex (Caminhão)**
> Tem um custo de "partida" (alocação de memória), mas uma vez em movimento, processa cargas massivas e complexas (JSONs aninhados, Gigabytes de texto) sem perder velocidade.

### Veredito

* **Use JFlex** quando tiver alto throughput (milhares de logs/s) e estruturas complexas.
* **Use Regex** para validações simples ou baixo volume.

---

### Arquitetura do Sistema

O projeto simula um pipeline real de ingestão de dados, totalmente containerizado.

![1-0_system_arc.png](assets/1-0_system_arc.png)