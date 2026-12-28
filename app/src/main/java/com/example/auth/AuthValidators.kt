package com.example.auth

enum class PasswordStrength(val label: String, val score: Int) {
    EMPTY("Enter password", 0),
    WEAK("Weak", 1),
    FAIR("Fair", 2),
    STRONG("Strong", 3),
    VERY_STRONG("Very strong", 4),
}

object AuthValidators {
    const val USERNAME_MAX_LENGTH = 16
    const val PASSWORD_MIN_LENGTH = 8
    const val PASSWORD_MAX_LENGTH = 16

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME_ALLOWED_REGEX = Regex("^[A-Za-z0-9_]+$")

    private val RESERVED_USERNAMES = setOf(
        "admin", "root", "support", "swift", "swiftcub", "wca",
        "mod", "staff", "system", "guest", "owner", "official",
        "null", "bot", "help", "api", "auth", "login",
    )

    private val BLOCKED_SUBSTRINGS = listOf(
        "fuck", "shit", "bitch", "asshole", "nigger", "faggot",
        "cunt", "whore", "slut", "nazi", "porn", "sex",
    )

    fun validateEmail(raw: String): String? {
        val email = raw.trim()
        return when {
            email.isEmpty() -> "Email address is required."
            email.length > 254 -> "Email address is too long."
            !EMAIL_REGEX.matches(email) -> "Enter a valid email address."
            else -> null
        }
    }

    fun validateUsername(raw: String): String? {
        val username = raw.trim()
        val lower = username.lowercase()
        return when {
            username.isEmpty() -> "Username is required."
            username.length > USERNAME_MAX_LENGTH ->
                "Username must be $USERNAME_MAX_LENGTH characters or fewer."
            !USERNAME_ALLOWED_REGEX.matches(username) ->
                "Use only letters, numbers, and underscores (_)."
            lower in RESERVED_USERNAMES ->
                "This username is reserved. Choose another."
            BLOCKED_SUBSTRINGS.any { lower.contains(it) } ->
                "This username contains disallowed words."
            else -> null
        }
    }

    fun validateSignInPassword(raw: String): String? = when {
        raw.isEmpty() -> "Password is required."
        else -> null
    }

    fun validateRegistrationPassword(raw: String): String? = when {
        raw.isEmpty() -> "Password is required."
        raw.length < PASSWORD_MIN_LENGTH ->
            "Password must be at least $PASSWORD_MIN_LENGTH characters."
        raw.length > PASSWORD_MAX_LENGTH ->
            "Password must be $PASSWORD_MAX_LENGTH characters or fewer."
        raw.contains(' ') ->
            "Password cannot contain spaces."
        else -> null
    }

    fun validateConfirmPassword(password: String, confirm: String): String? = when {
        confirm.isEmpty() -> "Confirm your password."
        password != confirm -> "Passwords do not match."
        else -> null
    }

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength.EMPTY
        if (password.length < PASSWORD_MIN_LENGTH || password.length > PASSWORD_MAX_LENGTH) {
            return PasswordStrength.WEAK
        }
        var points = 0
        if (password.length >= 10) points += 1
        if (password.any { it.isLowerCase() } && password.any { it.isUpperCase() }) points += 1
        if (password.any { it.isDigit() }) points += 1
        if (password.any { !it.isLetterOrDigit() }) points += 1

        return when (points) {
            0, 1 -> PasswordStrength.WEAK
            2 -> PasswordStrength.FAIR
            3 -> PasswordStrength.STRONG
            else -> PasswordStrength.VERY_STRONG
        }
    }
}
