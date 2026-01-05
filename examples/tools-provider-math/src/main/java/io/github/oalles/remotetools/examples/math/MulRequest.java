package io.github.oalles.remotetools.examples.math;

/**
 * Input DTO for the multiply tool.
 */
public class MulRequest {
    private Integer a;
    private Integer b;

    public MulRequest() {
    }

    public MulRequest(Integer a, Integer b) {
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
