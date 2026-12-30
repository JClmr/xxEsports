package com.xxesports.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthFilter(
    private val jwtService: JwtService,
    private val jdbc: JdbcTemplate,
) : OncePerRequestFilter() {
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, filterChain: FilterChain) {
        val header = request.getHeader("Authorization")
        if (header != null && header.startsWith("Bearer ")) {
            val token = header.removePrefix("Bearer ").trim()
            val userId = jwtService.parseUserId(token)
            if (userId != null) {
                val rows = jdbc.query(
                    """
                    select u.email, u.status, s.role as staff_role
                    from users u left join staff_members s on s.user_id = u.id
                    where u.id = ?
                    """.trimIndent(),
                    { rs, _ -> Triple(rs.getString("email"), rs.getString("status"), rs.getString("staff_role")) },
                    userId,
                )
                val row = rows.firstOrNull()
                if (row != null && row.second == "ACTIVE") {
                    val principal = AuthPrincipal(userId, row.first, row.third)
                    val auth = UsernamePasswordAuthenticationToken(principal, null, emptyList())
                    SecurityContextHolder.getContext().authentication = auth
                }
            }
        }
        filterChain.doFilter(request, response)
    }
}
