package com.xxesports.security

import java.util.UUID

data class AuthPrincipal(
    val userId: UUID,
    val email: String,
    val staffRole: String?,
)
