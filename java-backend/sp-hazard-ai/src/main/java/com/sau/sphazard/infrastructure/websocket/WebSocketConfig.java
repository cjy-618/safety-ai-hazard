package com.sau.sphazard.infrastructure.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final InferenceWebSocketHandler inferenceWebSocketHandler;
    private final InferenceWebSocketAuthInterceptor inferenceWebSocketAuthInterceptor;

    public WebSocketConfig(InferenceWebSocketHandler inferenceWebSocketHandler,
                           InferenceWebSocketAuthInterceptor inferenceWebSocketAuthInterceptor) {
        this.inferenceWebSocketHandler = inferenceWebSocketHandler;
        this.inferenceWebSocketAuthInterceptor = inferenceWebSocketAuthInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(inferenceWebSocketHandler, "/ws/inference/tasks/*")
                .addInterceptors(inferenceWebSocketAuthInterceptor)
                .setAllowedOrigins("*");
    }
}
