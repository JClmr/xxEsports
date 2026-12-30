package com.xxesports.config

import com.xxesports.realtime.RealtimeService
import com.xxesports.security.JwtService
import org.springframework.context.annotation.Configuration
import org.springframework.http.server.ServerHttpRequest
import org.springframework.http.server.ServerHttpResponse
import org.springframework.web.socket.WebSocketHandler
import org.springframework.web.socket.config.annotation.EnableWebSocket
import org.springframework.web.socket.config.annotation.WebSocketConfigurer
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry
import org.springframework.web.socket.server.HandshakeInterceptor
import org.springframework.web.util.UriComponentsBuilder

@Configuration
@EnableWebSocket
class WebSocketConfig(
    private val realtimeService: RealtimeService,
    private val jwtService: JwtService,
) : WebSocketConfigurer {
    override fun registerWebSocketHandlers(registry: WebSocketHandlerRegistry) {
        val interceptor = object : HandshakeInterceptor {
            override fun beforeHandshake(
                request: ServerHttpRequest, response: ServerHttpResponse, wsHandler: WebSocketHandler, attributes: MutableMap<String, Any>,
            ): Boolean {
                val token = UriComponentsBuilder.fromUri(request.uri).build().queryParams.getFirst("token")
                val userId = token?.let { jwtService.parseUserId(it) } ?: return false
                attributes["userId"] = userId
                return true
            }

            override fun afterHandshake(
                request: ServerHttpRequest, response: ServerHttpResponse, wsHandler: WebSocketHandler, exception: Exception?,
            ) = Unit
        }
        registry.addHandler(realtimeService, "/ws").addInterceptors(interceptor).setAllowedOriginPatterns("*")
    }
}
