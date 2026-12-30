package com.xxesports.common

import org.springframework.http.HttpStatus

class ApiException(val status: HttpStatus, override val message: String) : RuntimeException(message)

fun badRequest(message: String): Nothing = throw ApiException(HttpStatus.BAD_REQUEST, message)
fun unauthorized(message: String = "请先登录"): Nothing = throw ApiException(HttpStatus.UNAUTHORIZED, message)
fun forbidden(message: String = "没有权限执行此操作"): Nothing = throw ApiException(HttpStatus.FORBIDDEN, message)
fun notFound(message: String = "资源不存在"): Nothing = throw ApiException(HttpStatus.NOT_FOUND, message)
fun conflict(message: String): Nothing = throw ApiException(HttpStatus.CONFLICT, message)
fun tooMany(message: String): Nothing = throw ApiException(HttpStatus.TOO_MANY_REQUESTS, message)
