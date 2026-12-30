package com.xxesports.web

import com.xxesports.common.notFound
import com.xxesports.security.AuthContext
import com.xxesports.service.OrderService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/player")
class PlayerController(
    private val orders: OrderService,
    private val auth: AuthContext,
) {
    @GetMapping("/offers")
    fun offerList(): List<Map<String, Any?>> = orders.playerOffers(auth.requireStaff("PLAYER").userId)

    @PostMapping("/offers/{orderId}/accept")
    fun accept(@PathVariable orderId: String): Map<String, Any?> = orders.playerAccept(auth.requireStaff("PLAYER").userId, parse(orderId))

    @PostMapping("/offers/{orderId}/decline")
    fun decline(@PathVariable orderId: String): Map<String, Any?> = orders.playerDecline(auth.requireStaff("PLAYER").userId, parse(orderId))

    @GetMapping("/orders")
    fun myOrders(): List<Map<String, Any?>> = orders.playerOrders(auth.requireStaff("PLAYER").userId)

    @GetMapping("/orders/{orderId}")
    fun order(@PathVariable orderId: String): Map<String, Any?> = orders.staffOrderDetail(auth.requireStaff("PLAYER"), parse(orderId))

    @PostMapping("/orders/{orderId}/start")
    fun start(@PathVariable orderId: String): Map<String, Any?> = orders.start(auth.requireStaff("PLAYER"), parse(orderId))

    @PostMapping("/orders/{orderId}/complete")
    fun complete(@PathVariable orderId: String, @RequestBody req: CompleteOrderRequest): Map<String, Any?> =
        orders.complete(auth.requireStaff("PLAYER"), parse(orderId), req.note, req.fileIds)

    private fun parse(raw: String): UUID = try { UUID.fromString(raw) } catch (_: Exception) { notFound("订单不存在") }
}
