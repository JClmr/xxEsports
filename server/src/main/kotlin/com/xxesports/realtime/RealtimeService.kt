package com.xxesports.realtime

import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.TextWebSocketHandler
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

@Service
class RealtimeService(private val mapper: ObjectMapper) : TextWebSocketHandler() {
    private val log = LoggerFactory.getLogger(RealtimeService::class.java)
    private val sessions = ConcurrentHashMap<UUID, CopyOnWriteArraySet<WebSocketSession>>()

    override fun afterConnectionEstablished(session: WebSocketSession) {
        val userId = session.attributes["userId"] as? UUID ?: run { session.close(); return }
        sessions.computeIfAbsent(userId) { CopyOnWriteArraySet() }.add(session)
    }

    override fun afterConnectionClosed(session: WebSocketSession, status: org.springframework.web.socket.CloseStatus) {
        val userId = session.attributes["userId"] as? UUID ?: return
        sessions[userId]?.remove(session)
        if (sessions[userId]?.isEmpty() == true) sessions.remove(userId)
    }

    override fun handleTransportError(session: WebSocketSession, exception: Throwable) {
        log.debug("WebSocket transport error: {}", exception.message)
        afterConnectionClosed(session, org.springframework.web.socket.CloseStatus.SERVER_ERROR)
    }

    fun emit(userIds: Collection<UUID>, type: String, data: Map<String, Any?>) {
        if (userIds.isEmpty()) return
        val payload = mapper.writeValueAsString(
            mapOf(
                "eventId" to UUID.randomUUID().toString(), "type" to type,
                "occurredAt" to Instant.now().toString(), "data" to data,
            ),
        )
        val message = TextMessage(payload)
        userIds.distinct().forEach { userId ->
            sessions[userId]?.forEach { session ->
                try {
                    synchronized(session) { if (session.isOpen) session.sendMessage(message) }
                } catch (ex: Exception) {
                    log.debug("WebSocket send failed for {}: {}", userId, ex.message)
                }
            }
        }
    }
}
