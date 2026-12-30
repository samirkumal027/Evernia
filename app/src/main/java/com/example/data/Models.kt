package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Done(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val language: String = "en",
    val themeMode: String = "dark",
    val accentKey: String = "aurora",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val departmentTag: String = "Kumal AI",
    val lastMessage: String = "",
    val saved: Boolean = false,
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val hasImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkspaceNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "Personal",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkspaceTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "General",
    val kind: String = "task",
    val dueDate: String = "",
    val completed: Boolean = false,
    val streakCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExpenseEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val entryType: String = "expense",
    val category: String = "General",
    val dateLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetId: String = "",
    val targetType: String = "book",
    val title: String = "",
    val subtitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReadingProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookTitle: String = "",
    val currentChapter: Long = 0L,
    val progressPercent: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LibraryBookDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val author: String = "",
    val category: String = "Nepal History",
    val description: String = "",
    val coverKey: String = "nepal",
    val chapterTitle: String = "",
    val chapterContent: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "Update",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val topic: String = "General",
    val title: String = "",
    val body: String = "",
    val status: String = "approved",
    val reportCount: Long = 0L,
    val viewCount: Long = 0L,
    val mediaUrl: String = "",
    val mediaType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommunityComment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommunityNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val type: String = "like", // "like", "comment", "views"
    val postId: String = "",
    val postTitle: String = "",
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowingEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectChat(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),
    val peerAName: String = "",
    val peerBName: String = "",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun otherUserId(myUid: String): String =
        participants.firstOrNull { it != myUid }.orEmpty()

    fun otherUserName(myUid: String): String {
        val sorted = participants
        if (sorted.size < 2) return "Member"
        return if (sorted[0] == myUid) peerBName.ifBlank { "Member" } else peerAName.ifBlank { "Member" }
    }
}

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommunityReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetPostId: String = "",
    val reason: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val kumalChatEnabled: Boolean = true,
    val communityEnabled: Boolean = true,
    val maintenanceBanner: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

// --- Static Catalog Models ---
data class DepartmentInfo(
    val number: Int,
    val id: String,
    val name: String,
    val shortName: String,
    val subtitle: String,
    val iconKey: String,
    val tools: List<ToolInfo>,
    val primaryGroup: Boolean = false,
)

data class ToolInfo(
    val id: String,
    val name: String,
    val description: String,
    val deptId: String,
    val mode: String,
    val isCustom: Boolean = false,
)

data class CustomToolEntry(
    val id: String,
    val name: String,
    val description: String,
    val deptId: String,
    val actionType: String, // "url", "ai_prompt", "note"
    val targetValue: String,
) {
    fun toToolInfo(): ToolInfo {
        val mappedMode = when (actionType) {
            "url" -> "custom_url:$targetValue"
            "ai_prompt" -> "custom_ai:$targetValue"
            else -> "notes"
        }
        return ToolInfo(
            id = id,
            name = name,
            description = description.ifBlank {
                when (actionType) {
                    "url" -> targetValue
                    "ai_prompt" -> "Custom AI assistant shortcut"
                    else -> "Quick personal workspace shortcut"
                }
            },
            deptId = deptId,
            mode = mappedMode,
            isCustom = true,
        )
    }
}

data class BookChapter(
    val title: String,
    val summary: String,
    val content: String,
    val titleNe: String = "",
    val summaryNe: String = "",
    val contentNe: String = "",
) {
    fun localizedTitle(isNepali: Boolean): String = if (isNepali && titleNe.isNotBlank()) titleNe else title
    fun localizedSummary(isNepali: Boolean): String = if (isNepali && summaryNe.isNotBlank()) summaryNe else summary
    fun localizedContent(isNepali: Boolean): String = if (isNepali && contentNe.isNotBlank()) contentNe else content
}

data class DigitalBook(
    val id: String,
    val title: String,
    val author: String,
    val category: String,
    val subCategory: String,
    val description: String,
    val coverKey: String,
    val chapters: List<BookChapter>,
    val citationNote: String,
    val isRemote: Boolean = false,
    val titleNe: String = "",
    val subCategoryNe: String = "",
    val descriptionNe: String = "",
) {
    fun localizedTitle(isNepali: Boolean): String = if (isNepali && titleNe.isNotBlank()) titleNe else title
    fun localizedSubCategory(isNepali: Boolean): String = if (isNepali && subCategoryNe.isNotBlank()) subCategoryNe else subCategory
    fun localizedDescription(isNepali: Boolean): String = if (isNepali && descriptionNe.isNotBlank()) descriptionNe else description
}

data class ProjectCardInfo(
    val title: String,
    val description: String,
    val url: String,
    val tag: String,
)

data class DiscoverLink(
    val title: String,
    val description: String,
    val category: String,
    val url: String,
)

data class TriviaItem(
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
)

data class WeatherData(
    val city: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidity: Int,
    val windKmh: Double,
    val conditionLabel: String,
    val dailyHighs: List<Double>,
    val dailyLows: List<Double>,
    val dailyDays: List<String>,
    val pressureHpa: Int = 0,
    val precipitationMm: Double = 0.0,
    val uvIndexMax: Double = 0.0,
    val sunrise: String = "",
    val sunset: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
)

data class MarketProduct(
    val id: String,
    val title: String,
    val description: String,
    val priceUsd: Double,
    val stock: Int,
    val brand: String,
    val category: String,
    val thumbnailUrl: String,
    val rating: Double,
    val discountPercent: Double = 0.0,
    val images: List<String> = emptyList(),
    val isFoodItem: Boolean = false,
    val prepTimeMinutes: Int = 0,
    val calories: Int = 0,
    val cuisine: String = "",
)

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val source: String,
    val category: String, // "Nepal", "World", "Tech"
    val link: String,
    val imageUrl: String = "",
    val publishedAt: String = "",
)

data class NewspaperEdition(
    val dateLabel: String,
    val fetchedAtMillis: Long,
    val articles: List<NewsArticle>,
)

data class CurrencyInfo(
    val code: String,
    val name: String,
    val country: String,
    val flag: String,
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
)

data class Flashcard(
    val front: String,
    val back: String,
)
