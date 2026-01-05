package io.github.oalles.remotetools.examples.math;

import org.apache.dubbo.config.annotation.DubboService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;

/**
 * Math tool implementation for the example provider.
 */
@DubboService
public class MathServiceImpl implements MathService {

    private static final Logger logger = LoggerFactory.getLogger(MathServiceImpl.class);

    @Override
    @Tool(name = "math-add", description = "Adds two numbers")
    public AddResponse add(AddRequest request) {
        logger.info("➕ Add operation: {} + {}", request.a(), request.b());
        return new AddResponse(request.a() + request.b());
    }

    @Override
    @Tool(name = "math-mul", description = "Multiplies two numbers")
    public MulResponse mul(MulRequest request) {
        logger.info("✖️ Multiply operation: {} * {}", request.a(), request.b());
        return new MulResponse(request.a() * request.b());
    }
}
