package com.xxesports.security

import com.xxesports.common.forbidden
import com.xxesports.common.unauthorized
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component

@Component
class AuthContext {
    fun currentOrNull(): AuthPrincipal? =
        SecurityContextHolder.getContext().authentication?.principal as? AuthPrincipal

    fun requireUser(): AuthPrincipal = currentOrNull() ?: unauthorized()

    fun staffRoleOrNull(): String? = currentOrNull()?.staffRole

    fun requireStaff(vararg allowed: String): AuthPrincipal {
        val principal = requireUser()
        val role = principal.staffRole
        if (role == null || (allowed.isNotEmpty() && role !in allowed)) forbidden()
        return principal
    }
}
