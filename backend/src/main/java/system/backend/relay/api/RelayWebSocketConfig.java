package system.backend.relay.api;

import java.util.UUID;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import system.backend.auth.application.AuthSessionService;

@Configuration
@EnableWebSocketMessageBroker
public class RelayWebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final AuthSessionService sessions;
    public RelayWebSocketConfig(AuthSessionService sessions) { this.sessions = sessions; }

    @Override public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }
    @Override public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue");
        registry.setUserDestinationPrefix("/user");
        registry.setApplicationDestinationPrefixes("/app");
    }
    @Override public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override public Message<?> preSend(Message<?> message, MessageChannel channel) {
                var headers = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (headers == null) return message;
                StompCommand command = headers.getCommand();
                if (command == StompCommand.CONNECT) {
                    String bearer = headers.getFirstNativeHeader("Authorization");
                    if (bearer == null || !bearer.startsWith("Bearer ")) throw new IllegalArgumentException("Authentication required");
                    UUID deviceId = sessions.deviceForToken(bearer.substring(7));
                    if (deviceId == null) throw new IllegalArgumentException("A device-bound session is required");
                    headers.setUser(new UsernamePasswordAuthenticationToken(deviceId.toString(), null));
                } else if (command == StompCommand.SUBSCRIBE) {
                    if (headers.getUser() == null || !"/user/queue/relay".equals(headers.getDestination()))
                        throw new IllegalArgumentException("Subscription not allowed");
                } else if (command == StompCommand.SEND) {
                    throw new IllegalArgumentException("Client messages are not allowed");
                }
                return message;
            }
        });
    }
}
