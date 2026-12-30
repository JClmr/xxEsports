package com.xxesports.common

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException

@RestControllerAdvice
class GlobalExceptionHandler {
    private val log = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)

    @ExceptionHandler(ApiException::class)
    fun handleApi(ex: ApiException): ResponseEntity<Map<String, Any?>> =
        ResponseEntity.status(ex.status).body(mapOf("message" to ex.message, "error" to ex.status.name))

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ResponseEntity<Map<String, Any?>> {
        val msg = ex.bindingResult.fieldErrors.firstOrNull()?.defaultMessage ?: "请求参数不正确"
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(mapOf("message" to msg))
    }

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleUpload(ex: MaxUploadSizeExceededException): ResponseEntity<Map<String, Any?>> =
        ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(mapOf("message" to "图片大小不能超过 10MB"))

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadable(ex: HttpMessageNotReadableException): ResponseEntity<Map<String, Any?>> =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(mapOf("message" to "请求内容格式不正确"))

    @ExceptionHandler(Exception::class)
    fun handleOther(ex: Exception): ResponseEntity<Map<String, Any?>> {
        log.error("Unhandled request error", ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(mapOf("message" to "服务暂时开小差了，请稍后重试"))
    }
}
