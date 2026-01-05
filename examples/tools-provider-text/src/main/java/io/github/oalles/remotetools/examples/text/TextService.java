package io.github.oalles.remotetools.examples.text;

/**
 * Dubbo service interface for text example tools.
 */
public interface TextService {
    UppercaseResponse uppercase(UppercaseRequest request);

    WordCountResponse wordCount(WordCountRequest request);
}
