package com.xxesports.web

import com.xxesports.common.badRequest
import com.xxesports.common.forbidden
import com.xxesports.common.notFound
import com.xxesports.security.AuthContext
import com.xxesports.service.StorageService
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.TimeUnit

@RestController
@RequestMapping("/api/v1/files")
class FileController(
    private val storage: StorageService,
    private val auth: AuthContext,
) {
    @PostMapping
    fun upload(@RequestParam("file") file: MultipartFile, @RequestParam(defaultValue = "CHAT") kind: String): Map<String, Any?> {
        val principal = auth.requireUser()
        val safeKind = kind.uppercase()
        when (safeKind) {
            "PRODUCT", "ANNOUNCEMENT" -> if (principal.staffRole !in listOf("OWNER", "MANAGER")) forbidden("只有老板或店长可以上传商品/公告图片")
            "EVIDENCE" -> Unit
            "CHAT", "AVATAR", "REVIEW" -> Unit
            else -> badRequest("不支持的文件用途")
        }
        if (file.isEmpty) badRequest("请选择图片")
        if (file.size > 10 * 1024 * 1024) badRequest("图片大小不能超过 10MB")
        val safeName = file.originalFilename?.substringAfterLast('/')?.substringAfterLast('\\')?.take(120)
        return storage.store(principal.userId, safeName, file.contentType, safeKind, file.bytes)
    }

    @GetMapping("/{id}/content")
    fun content(
        @PathVariable id: String,
        @RequestParam(required = false) exp: String?,
        @RequestParam(required = false) sig: String?,
    ): ResponseEntity<Resource> {
        val fid = try { UUID.fromString(id) } catch (_: Exception) { notFound("文件不存在") }
        val record = storage.find(fid) ?: notFound("文件不存在")
        val isPublic = record["public"] == true
        if (!isPublic && !storage.verifySignature(id, exp, sig)) forbidden("图片链接已失效，请刷新后重试")
        val path = storage.pathOf(record)
        if (!java.nio.file.Files.exists(path)) notFound("文件不存在")
        val resource = FileSystemResource(path)
        val filename = URLEncoder.encode((record["originalName"] as? String) ?: "${id}.jpg", StandardCharsets.UTF_8).replace("+", "%20")
        val cache = if (isPublic) CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic() else CacheControl.noStore()
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(record["mime"] as String))
            .contentLength((record["sizeBytes"] as Number).toLong())
            .cacheControl(cache)
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"$filename\"")
            .body(resource)
    }
}
