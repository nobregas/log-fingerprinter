package com.analyser.service;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import com.analyzer.lexer.LogLexer;
import org.springframework.amqp.core.Message;

import java.io.StringReader;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

@Service
public class LogConsumer {

    // Metric counters to measure the performance
    private final AtomicLong totalProcessed = new AtomicLong(0);

    // --- SETUP OF THE ADVERSARY (JAVA REGEX) ---
    private static final Pattern UUID_PATTERN = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern IP_PATTERN = Pattern.compile("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}");
    private static final Pattern NUM_PATTERN = Pattern.compile("\\d+");

    @RabbitListener(queues = "${app.queue.name}")
    public void consumeLog(Message message) {

        try {
            // 0. Preparation of the data
            byte[] body = message.getBody();
            String logMessage = new String(body);

            // ========================================================
            // ROUND 1: JFLEX 
            // ========================================================
            LogLexer lexer = new LogLexer(new StringReader(logMessage));
            // Ensure to metric the DFA performance not the allocation time
            long startJFlex = System.nanoTime();

            while (lexer.yylex() != -1) {
                // Void loop to consume the stream
            }
            String normalizedTemplate = lexer.getFingerprint();

            long timeJFlex = System.nanoTime() - startJFlex;

            // ========================================================
            // ROUND 2: JAVA REGEX 
            // ========================================================
            long startRegex = System.nanoTime();

            String regexResult = logMessage;
            regexResult = UUID_PATTERN.matcher(regexResult).replaceAll("{UUID}");
            regexResult = IP_PATTERN.matcher(regexResult).replaceAll("{IP}");
            regexResult = NUM_PATTERN.matcher(regexResult).replaceAll("{NUMBER}");

            long timeRegex = System.nanoTime() - startRegex;


            // ========================================================
            // Final Step
            // ========================================================
            String fingerprintHash = generateHexHash(normalizedTemplate);


            // ========================================================
            // RESULTS
            // ========================================================
            long count = totalProcessed.incrementAndGet();

            if (count % 50 == 0) {
                printBenchmark(
                        count,
                        logMessage.substring(0, Math.min(logMessage.length(), 100)) + "...",
                        normalizedTemplate,
                        fingerprintHash,
                        timeJFlex,
                        timeRegex
                );
            }

        } catch (Exception e) {
            System.err.println("Error processing the log: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private String generateHexHash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(input.getBytes(StandardCharsets.UTF_8));

            StringBuilder hexString = new StringBuilder(2 * encodedhash.length);
            for (byte b : encodedhash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return "error-hashing";
        }
    }

    private void printBenchmark(long count, String original, String fingerprint, String fingerprintHash, long tJFlex, long tRegex) {
        if (tJFlex == 0) tJFlex = 1;

        double speedup = (double) tRegex / tJFlex;
        String winner = (tJFlex < tRegex) ? "JFLEX" : "REGEX";

        System.out.println("==================================================");
        System.out.println("Log #" + count + " processed");
        System.out.println("Original:    " + original);
        System.out.println("Fingerprint: " + fingerprint);
        System.out.println("Fingerprint ID: " + fingerprintHash);
        System.out.println("");
        System.out.println("Time JFlex (DFA):   " + String.format("%8d", tJFlex) + " ns (" + (tJFlex / 1000.0) + " µs)");
        System.out.println("Time Regex (NFA):   " + String.format("%8d", tRegex) + " ns (" + (tRegex / 1000.0) + " µs)");
        System.out.println("");
        System.out.println("Winner: " + winner + " (" + String.format("%.2f", speedup) + "x mais rápido)");
        System.out.println("==================================================");
    }
}