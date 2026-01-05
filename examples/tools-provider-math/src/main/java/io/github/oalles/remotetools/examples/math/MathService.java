package io.github.oalles.remotetools.examples.math;

/**
 * Dubbo service interface for math example tools.
 */
public interface MathService {
    AddResponse add(AddRequest request);

    MulResponse mul(MulRequest request);
}
