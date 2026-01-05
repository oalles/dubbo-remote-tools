package io.github.oalles.remotetools.examples.math;

/**
 * Input DTO for the add tool.
 */
public class AddRequest {

    private Integer a;
    private Integer b;

    public AddRequest() {
    }

    public AddRequest(Integer a, Integer b) {
        this.a = a;
        this.b = b;
    }

    public Integer a() {
        return a;
    }

    public Integer b() {
        return b;
    }

    public void setA(Integer a) {
        this.a = a;
    }

    public void setB(Integer b) {
        this.b = b;
    }
}

