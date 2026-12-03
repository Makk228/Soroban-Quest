package com.sorobanquest.api.rest.progress

import com.sorobanquest.identity.api.AuthenticatedUser
import com.sorobanquest.progression.api.ProgressionService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class DashboardController(
    private val progression: ProgressionService,
) {
    @GetMapping("/api/v1/me/dashboard")
    fun dashboard(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): Map<String, Any> =
        runBlocking {
            val profile = async(Dispatchers.IO) { progression.profile(user.userId) }
            val skills = async(Dispatchers.IO) { progression.skills(user.userId) }
            val achievements = async(Dispatchers.IO) { progression.achievements(user.userId) }
            mapOf("profile" to profile.await(), "skills" to skills.await(), "achievements" to achievements.await())
        }
}
