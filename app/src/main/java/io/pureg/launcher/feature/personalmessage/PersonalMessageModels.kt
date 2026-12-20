package io.pureg.launcher.feature.personalmessage

import androidx.compose.runtime.Immutable

enum class PersonalMessageSource {
    SURPRISE,
    SPECIAL_DATE,
    DAILY,
}

@Immutable
data class PersonalMessageDateEntry(
    val day: Int,
    val month: Int,
    val rawText: String,
)

@Immutable
data class ParsedPersonalMessageFeed(
    val prompts: List<String> = emptyList(),
    val surpriseRaw: String? = null,
    val specialDateEntries: List<PersonalMessageDateEntry> = emptyList(),
    val dailyMessages: List<String> = emptyList(),
) {
    val stats: PersonalMessageFeedStats
        get() = PersonalMessageFeedStats(
            promptsCount = prompts.size,
            dailyMessagesCount = dailyMessages.size,
            specialDateMessagesCount = specialDateEntries.size,
            hasSurprise = !surpriseRaw.isNullOrBlank(),
        )
}

@Immutable
data class PersonalMessageFeedStats(
    val promptsCount: Int = 0,
    val dailyMessagesCount: Int = 0,
    val specialDateMessagesCount: Int = 0,
    val hasSurprise: Boolean = false,
) {
    val totalMessagesCount: Int
        get() = dailyMessagesCount + specialDateMessagesCount + if (hasSurprise) 1 else 0
}

@Immutable
data class ResolvedPersonalMessage(
    val source: PersonalMessageSource,
    val promptText: String,
    val messageText: String,
    val signature: String,
    val isCustomPrompt: Boolean = false,
)

sealed interface PersonalMessageSyncStatus {
    data object Idle : PersonalMessageSyncStatus
    data object Syncing : PersonalMessageSyncStatus
    data class Success(
        val promptsCount: Int,
        val messagesCount: Int,
        val hasActiveForToday: Boolean,
        val syncedAtMillis: Long,
    ) : PersonalMessageSyncStatus

    data object InvalidUrl : PersonalMessageSyncStatus
    data object EmptyContent : PersonalMessageSyncStatus
    data class NetworkFailure(
        val httpStatusCode: Int? = null,
    ) : PersonalMessageSyncStatus
}

@Immutable
data class PersonalMessageUiState(
    val isEnabled: Boolean = false,
    val feedUrl: String = "",
    val activeMessage: ResolvedPersonalMessage? = null,
    val isRevealed: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val stats: PersonalMessageFeedStats = PersonalMessageFeedStats(),
    val syncStatus: PersonalMessageSyncStatus = PersonalMessageSyncStatus.Idle,
)
