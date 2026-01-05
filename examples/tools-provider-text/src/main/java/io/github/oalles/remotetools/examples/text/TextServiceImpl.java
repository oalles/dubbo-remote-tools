package io.github.oalles.remotetools.examples.text;

import org.apache.dubbo.config.annotation.DubboService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;

import java.util.StringTokenizer;

/**
 * Text tool implementation for the example provider.
 */
@DubboService
public class TextServiceImpl implements TextService {

    private static final Logger logger = LoggerFactory.getLogger(TextServiceImpl.class);

    @Override
    @Tool(name = "text-uppercase", description = "Uppercases a string")
    public UppercaseResponse uppercase(UppercaseRequest request) {
        String input = request.text();
        String result = input == null ? "" : input.toUpperCase();
        logger.info("🔠 Uppercase: input='{}' result='{}'", input, result);
        return new UppercaseResponse(result);
    }

    @Override
    @Tool(name = "text-wordCount", description = "Counts words in a string")
    public WordCountResponse wordCount(WordCountRequest request) {
        String input = request.text();
        if (input == null || input.isBlank()) {
            logger.info("🧮 Word count: input='{}' count=0", input);
            return new WordCountResponse(0);
        }
        StringTokenizer tokenizer = new StringTokenizer(input);
        int count = tokenizer.countTokens();
        logger.info("🧮 Word count: input='{}' count={}", input, count);
        return new WordCountResponse(count);
    }
}
