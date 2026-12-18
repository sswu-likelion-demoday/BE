package com.sujeongring.domain.chat.repository;

import com.sujeongring.domain.chat.entity.ChatMessage;
import com.sujeongring.domain.chat.enums.MessageType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository
        extends JpaRepository<ChatMessage, Long> {

    Optional<ChatMessage> findTopByChatRoomIdOrderByIdDesc(
            Long chatRoomId
    );

    @Query("""
            SELECT m
            FROM ChatMessage m
            WHERE m.chatRoom.id IN :chatRoomIds
              AND m.id = (
                  SELECT MAX(latest.id)
                  FROM ChatMessage latest
                  WHERE latest.chatRoom = m.chatRoom
              )
            """)
    List<ChatMessage> findLatestByChatRoomIds(
            @Param("chatRoomIds") Collection<Long> chatRoomIds
    );

    @Query("""
            SELECT m.chatRoom.id AS chatRoomId, COUNT(m) AS unreadCount
            FROM ChatMessage m
            LEFT JOIN ChatReadStatus rs
              ON rs.chatRoom = m.chatRoom AND rs.user.id = :userId
            LEFT JOIN rs.lastReadMessage lastRead
            WHERE m.chatRoom.id IN :chatRoomIds
              AND m.id > COALESCE(lastRead.id, 0)
              AND (m.sender IS NULL OR m.sender.id <> :userId)
            GROUP BY m.chatRoom.id
            """)
    List<UnreadCount> countUnreadMessagesByChatRoomIds(
            @Param("chatRoomIds") Collection<Long> chatRoomIds,
            @Param("userId") Long userId
    );

    interface UnreadCount {
        Long getChatRoomId();
        long getUnreadCount();
    }

    List<ChatMessage> findByChatRoomIdOrderByIdDesc(
            Long chatRoomId,
            Pageable pageable
    );

    List<ChatMessage> findByChatRoomIdOrderByIdAsc(Long chatRoomId);

    List<ChatMessage> findByChatRoomIdAndIdLessThanOrderByIdDesc(
            Long chatRoomId,
            Long cursor,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(m)
            FROM ChatMessage m
            WHERE m.chatRoom.id = :chatRoomId
              AND m.id > :lastReadMessageId
              AND (m.sender IS NULL OR m.sender.id <> :userId)
            """)
    long countUnreadMessages(
            @Param("chatRoomId") Long chatRoomId,
            @Param("userId") Long userId,
            @Param("lastReadMessageId") Long lastReadMessageId
    );

    @Query("""
        SELECT COUNT(m)
        FROM ChatMessage m
        WHERE m.chatRoom.id = :chatRoomId
          AND m.messageType = :messageType
          AND m.createdAt >= :openedAt
        """)
    long countMessagesAfterQuestOpened(
            @Param("chatRoomId") Long chatRoomId,
            @Param("messageType") MessageType messageType,
            @Param("openedAt") LocalDateTime openedAt
    );

    @Query("""
        SELECT COUNT(m)
        FROM ChatMessage m
        WHERE m.chatRoom.id = :chatRoomId
          AND m.messageType = :messageType
          AND m.createdAt >= :openedAt
          AND m.id <= :triggerMessageId
        """)
    long countMessagesAfterQuestOpenedUntilMessage(
            @Param("chatRoomId") Long chatRoomId,
            @Param("messageType") MessageType messageType,
            @Param("openedAt") LocalDateTime openedAt,
            @Param("triggerMessageId") Long triggerMessageId
    );

    @Query("""
        SELECT COUNT(m)
        FROM ChatMessage m
        WHERE m.chatRoom.id = :chatRoomId
          AND m.sender.id = :userId
          AND m.messageType = :messageType
          AND m.createdAt >= :openedAt
        """)
    long countUserMessagesAfterQuestOpened(
            @Param("chatRoomId") Long chatRoomId,
            @Param("userId") Long userId,
            @Param("messageType") MessageType messageType,
            @Param("openedAt") LocalDateTime openedAt
    );

    @Query("""
        SELECT COUNT(m)
        FROM ChatMessage m
        WHERE m.chatRoom.id = :chatRoomId
          AND m.sender.id = :userId
          AND m.messageType = :messageType
          AND m.createdAt >= :openedAt
          AND m.id <= :triggerMessageId
        """)
    long countUserMessagesAfterQuestOpenedUntilMessage(
            @Param("chatRoomId") Long chatRoomId,
            @Param("userId") Long userId,
            @Param("messageType") MessageType messageType,
            @Param("openedAt") LocalDateTime openedAt,
            @Param("triggerMessageId") Long triggerMessageId
    );

    @Query("""
        SELECT m
        FROM ChatMessage m
        JOIN FETCH m.sender s
        WHERE m.chatRoom.id = :chatRoomId
          AND m.messageType = :messageType
          AND m.createdAt >= :openedAt
        ORDER BY m.id ASC
        """)
    List<ChatMessage> findMessagesAfterQuestOpened(
            @Param("chatRoomId") Long chatRoomId,
            @Param("messageType") MessageType messageType,
            @Param("openedAt") LocalDateTime openedAt
    );

    @Query("""
        SELECT m
        FROM ChatMessage m
        JOIN FETCH m.sender s
        WHERE m.chatRoom.id = :chatRoomId
          AND m.messageType = :messageType
          AND m.createdAt >= :openedAt
          AND m.id <= :triggerMessageId
        ORDER BY m.id ASC
        """)
    List<ChatMessage> findMessagesAfterQuestOpenedUntilMessage(
            @Param("chatRoomId") Long chatRoomId,
            @Param("messageType") MessageType messageType,
            @Param("openedAt") LocalDateTime openedAt,
            @Param("triggerMessageId") Long triggerMessageId
    );

    @Query("""
        SELECT m
        FROM ChatMessage m
        JOIN FETCH m.sender s
        WHERE m.chatRoom.id = :chatRoomId
          AND m.messageType = :messageType
          AND m.createdAt >= :stageOpenedAt
          AND m.createdAt < :quizOpenedAt
        ORDER BY m.id ASC
        """)
    List<ChatMessage> findStageMessages(
            @Param("chatRoomId") Long chatRoomId,
            @Param("messageType") MessageType messageType,
            @Param("stageOpenedAt") LocalDateTime stageOpenedAt,
            @Param("quizOpenedAt") LocalDateTime quizOpenedAt
    );
}
