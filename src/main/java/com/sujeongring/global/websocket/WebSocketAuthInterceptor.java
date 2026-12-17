package com.sujeongring.global.websocket;

import com.sujeongring.domain.auth.exception.AuthErrorCode;
import com.sujeongring.domain.chat.exception.ChatErrorCode;
import com.sujeongring.domain.chat.service.ChatRoomService;
import com.sujeongring.global.error.exception.BaseException;
import com.sujeongring.global.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import com.sujeongring.domain.user.entity.User;
import com.sujeongring.domain.user.enums.UserStatus;
import com.sujeongring.domain.user.repository.UserRepository;
import org.springframework.stereotype.Component;

import java.util.Collections;

@Component
@RequiredArgsConstructor
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";
    private final ChatRoomService chatRoomService;
    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public Message<?> preSend(
            Message<?> message,
            MessageChannel channel
    ) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(
                        message,
                        StompHeaderAccessor.class
                );

        if (accessor == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())
                || StompCommand.STOMP.equals(accessor.getCommand())) {
            authenticate(accessor);
        }

        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            authorizeSubscribe(accessor);
        }

        return message;
    }

    private void authenticate(StompHeaderAccessor accessor) {

        String authorization =
                accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);

        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)) {
            throw new BaseException(AuthErrorCode.UNAUTHORIZED);
        }

        String token =
                authorization.substring(BEARER_PREFIX.length());

        Long userId =
                jwtTokenProvider.validateAccessToken(token);

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new BaseException(
                                AuthErrorCode.INVALID_ACCESS_TOKEN
                        )
                );

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BaseException(
                    AuthErrorCode.INVALID_ACCESS_TOKEN
            );
        }

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        userId,
                        null,
                        Collections.emptyList()
                );

        accessor.setUser(authentication);
    }

    private void authorizeSubscribe(StompHeaderAccessor accessor) {

        String destination = accessor.getDestination();

        if (destination == null) {
            return;
        }

        // 채팅방 구독일 때만 검사
        if (!destination.startsWith("/sub/chat/")) {
            return;
        }

        Authentication authentication =
                (Authentication) accessor.getUser();

        if (authentication == null) {
            throw new BaseException(AuthErrorCode.UNAUTHORIZED);
        }

        Long userId = (Long) authentication.getPrincipal();

        String remaining =
                destination.substring("/sub/chat/".length());

        String chatRoomIdValue =
                remaining.split("/")[0];

        Long chatRoomId;

        try {
            chatRoomId = Long.valueOf(chatRoomIdValue);
        } catch (NumberFormatException e) {
            throw new BaseException(ChatErrorCode.CHAT_ROOM_NOT_FOUND);
        }

        chatRoomService.getAccessibleChatRoom(
                chatRoomId,
                userId
        );
    }
}