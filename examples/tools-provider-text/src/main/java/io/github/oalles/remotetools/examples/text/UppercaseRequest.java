package io.github.oalles.remotetools.examples.text;

/**
 * Input DTO for the uppercase tool.
 */
public class UppercaseRequest {
    private String text;

    public UppercaseRequest() {
    }

    public UppercaseRequest(String text) {
        this.text = text;
    }

    public String text() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
