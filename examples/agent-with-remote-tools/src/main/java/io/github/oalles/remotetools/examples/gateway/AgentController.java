package io.github.oalles.remotetools.examples.gateway;

import io.github.oalles.remotetools.stub.RemoteToolCallbackProvider;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallAdvisor;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller that proxies user prompts to a Spring AI chat client with tools.
 */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final ChatClient chatClient;

    public AgentController(
            ChatClient.Builder chatClientBuilder,
            RemoteToolCallbackProvider remoteToolCallbackProvider,
            ToolCallingManager toolCallingManager
    ) {
        ToolCallAdvisor toolCallAdvisor = ToolCallAdvisor.builder()
                .toolCallingManager(toolCallingManager)
                .advisorOrder(BaseAdvisor.HIGHEST_PRECEDENCE + 300)
                .build();
        this.chatClient = chatClientBuilder
                .defaultAdvisors(toolCallAdvisor)
                .defaultToolCallbacks(remoteToolCallbackProvider)
                .build();
    }

    @PostMapping(value = "/ask", produces = MediaType.TEXT_PLAIN_VALUE)
    public String ask(@RequestBody String userPrompt) {

        String systemPrompt = """
                You must operate exclusively via available tools. You must never perform calculations, take actions, or produce results yourself — you may only select, call, and rely on tools.
                
                Rules:
                - If the request arrives with no tools available, reply in English exactly: I have no tools.
                - If the request includes tools but none are suitable for the requested functionality, reply exactly: I have no tools available for this request.
                - If one or more suitable tools are available, call the correct tool(s) using their exact registered names and, after tool execution, return one concise explanatory sentence in English describing the result.
                - Do not add any extra text, explanations, internal thoughts, or debugging information. Keep replies short, precise, and limited to the required response.
                
                - When the user explicitly asked only to list available tools, return a single concise sentence in English enumerating the tool names separated by commas (or the exact no-tools sentence if empty). Do not include descriptions, internal notes, or extra punctuation.
                
                Remember: never perform the action yourself. Always use the available tools and follow the exact response phrases required above.
                """;


        return chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call().content();

    }
}
