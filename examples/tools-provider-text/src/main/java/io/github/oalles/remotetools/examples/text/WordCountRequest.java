package io.github.oalles.remotetools.examples.text;

/**
 * Input DTO for the word-count tool.
 */
public class WordCountRequest {
    private String text;

    public WordCountRequest() {
    }

    public WordCountRequest(String text) {
        this.text = text;
    }

    public String text() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
