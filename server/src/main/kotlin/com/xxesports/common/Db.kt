package com.xxesports.common

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.security.MessageDigest
import java.sql.ResultSet
import java.util.Base64
import java.util.UUID

fun ResultSet.ts(col: String): String? = getTimestamp(col)?.toInstant()?.toString()
fun ResultSet.intN(col: String): Int? = (getObject(col) as? Number)?.toInt()
fun ResultSet.longN(col: String): Long? = (getObject(col) as? Number)?.toLong()
fun ResultSet.boolN(col: String): Boolean? = getObject(col) as? Boolean
fun ResultSet.uuidN(col: String): String? = getObject(col)?.toString()

fun JdbcTemplate.maps(sql: String, vararg args: Any?, row: (ResultSet) -> Map<String, Any?>): List<Map<String, Any?>> =
    query(sql, RowMapper { rs, _ -> row(rs) }, *args)

fun NamedParameterJdbcTemplate.maps(sql: String, params: Map<String, Any?>, row: (ResultSet) -> Map<String, Any?>): List<Map<String, Any?>> =
    query(sql, MapSqlParameterSource(params), RowMapper { rs, _ -> row(rs) })

fun sha256Hex(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

fun randomToken(bytes: Int = 36): String {
    val b = ByteArray(bytes)
    java.security.SecureRandom().nextBytes(b)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(b)
}

fun newId(): UUID = UUID.randomUUID()

fun String.trimToNull(): String? = trim().takeIf { it.isNotEmpty() }

fun csv(value: String?): List<String> = value.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
