package com.xxesports.web

import com.xxesports.common.badRequest
import com.xxesports.common.notFound
import com.xxesports.security.AuthContext
import com.xxesports.service.OrderService
import com.xxesports.service.ViewService
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class CreateOrderRequest(
    val productId: String = "", val skuId: String = "", val quantity: Int = 1,
    val gameAccount: String = "", val serverName: String = "", val note: String = "", val scheduledAt: String? = null,
)
data class PayOrderRequest(val method: String = "MOCK")
data class CancelOrderRequest(val reason: String = "")
data class RejectCompletionRequest(val reason: String = "")
data class DisputeRequest(val reason: String = "", val description: String = "")
data class ReviewRequest(val rating: Int = 5, val content: String = "", val anonymous: Boolean = false)

@RestController
@RequestMapping("/api/v1/orders")
class OrderController(
    private val orders: OrderService,
    private val views: ViewService,
    private val jdbc: JdbcTemplate,
    private val auth: AuthContext,
) {
    @GetMapping
    fun list(): List<Map<String, Any?>> = orders.listCustomerOrders(auth.requireUser().userId)

    @PostMapping
    fun create(@RequestBody req: CreateOrderRequest): Map<String, Any?> {
        val userId = auth.requireUser().userId
        val pid = try { UUID.fromString(req.productId) } catch (_: Exception) { badRequest("商品不存在") }
        val sid = try { UUID.fromString(req.skuId) } catch (_: Exception) { badRequest("请选择服务规格") }
        return orders.createOrder(userId, pid, sid, req.quantity, req.gameAccount.trim(), req.serverName.trim(), req.note.trim(), req.scheduledAt)
    }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: String): Map<String, Any?> {
        val orderId = parse(id)
        val principal = auth.requireUser()
        val owner = jdbc.query("select user_id from orders where id=?", { rs, _ -> rs.getString("user_id") }, orderId).firstOrNull()
        if (owner != principal.userId.toString()) notFound("订单不存在")
        return views.orderDetail(orderId) ?: notFound("订单不存在")
    }

    @PostMapping("/{id}/pay")
    fun pay(@PathVariable id: String, @RequestBody(required = false) req: PayOrderRequest?): Map<String, Any?> =
        orders.pay(auth.requireUser().userId, parse(id), req?.method ?: "MOCK")

    @PostMapping("/{id}/cancel")
    fun cancel(@PathVariable id: String, @RequestBody(required = false) req: CancelOrderRequest?): Map<String, Any?> =
        orders.cancel(auth.requireUser().userId, parse(id), req?.reason.orEmpty())

    @PostMapping("/{id}/accept")
    fun accept(@PathVariable id: String): Map<String, Any?> = orders.accept(auth.requireUser().userId, parse(id))

    @PostMapping("/{id}/reject-completion")
    fun reject(@PathVariable id: String, @RequestBody req: RejectCompletionRequest): Map<String, Any?> =
        orders.rejectCompletion(auth.requireUser().userId, parse(id), req.reason)

    @PostMapping("/{id}/dispute")
    fun dispute(@PathVariable id: String, @RequestBody req: DisputeRequest): Map<String, Any?> =
        orders.openDispute(auth.requireUser().userId, parse(id), req.reason, req.description)

    @PostMapping("/{id}/reviews")
    fun review(@PathVariable id: String, @RequestBody req: ReviewRequest): Map<String, Any?> =
        orders.review(auth.requireUser().userId, parse(id), req.rating, req.content, req.anonymous)

    private fun parse(raw: String): UUID = try { UUID.fromString(raw) } catch (_: Exception) { notFound("订单不存在") }
}
