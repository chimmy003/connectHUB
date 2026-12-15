package com.chimilo.chat.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor =
                        MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }

                StompCommand command = accessor.getCommand();
                String destination = accessor.getDestination();
                if (StompCommand.CONNECT.equals(command) && accessor.getUser() == null) {
                    throw new IllegalArgumentException("Sign in before connecting to chat.");
                }
                if (StompCommand.SEND.equals(command)
                        && (destination == null || !destination.startsWith("/app/"))) {
                    throw new IllegalArgumentException("Chat messages must use an application destination.");
                }
                if (StompCommand.SUBSCRIBE.equals(command) && !isAllowedSubscription(destination)) {
                    throw new IllegalArgumentException("You cannot subscribe to that destination.");
                }
                return message;
            }
        });
    }

    private boolean isAllowedSubscription(String destination) {
        return "/topic/public".equals(destination)
                || "/topic/users".equals(destination)
                || "/topic/presence".equals(destination)
                || "/topic/typing".equals(destination)
                || "/user/queue/errors".equals(destination)
                || "/user/queue/conversation-updates".equals(destination)
                || "/user/queue/receipt-updates".equals(destination)
                || (destination != null && destination.matches(
                        "/user/queue/conversations/[0-9a-fA-F-]+(?:/typing)?"));
    }
}
