package com.alphabot.app.domain.model

data class ChatMessage(val role: Role, val text: String) {
    enum class Role { USER, ASSISTANT }
}
