package me.yxp.qfun.conf

import kotlinx.serialization.Serializable

/**
 * Configuration for [me.yxp.qfun.hook.social.DndNotifyBypass].
 * Pure Kotlin data model with zero Compose or Android UI dependencies.
 * All fields keep safe defaults to preserve backwards compatibility.
 */
@Serializable
data class DndNotifyConfig(
    // Priority 2: DND / mute bypass rules (every switch works independently)
    val enableFriendWhitelist: Boolean = false,
    val friendWhitelistUins: Set<String> = emptySet(),
    val enableGroupWhitelist: Boolean = false,
    val groupWhitelistUins: Set<String> = emptySet(),
    val enableGroupMemberWhitelist: Boolean = false,
    val groupMemberWhitelistUins: Set<String> = emptySet(),
    val enableAtMe: Boolean = true,
    val enableReplyMe: Boolean = true,
    val enableGroupAnnouncement: Boolean = true,
    // Notification delivery settings
    val enableSound: Boolean = true,
    val enableVibrate: Boolean = true,
    val cooldownSeconds: Int = DEFAULT_COOLDOWN_SECONDS,
    val silentInSameChat: Boolean = true,
    // Priority 1: remembered group selection for native QQ "重要消息仍然通知" batch tool
    val nativeImportantTargetGroups: Set<String> = emptySet(),
    val nativeImportantAtMe: Boolean = true,
    val nativeImportantReplyMe: Boolean = true,
    val nativeImportantGroupNotice: Boolean = true
) {
    companion object {
        const val DEFAULT_COOLDOWN_SECONDS = 3
        const val MIN_COOLDOWN_SECONDS = 0
        const val MAX_COOLDOWN_SECONDS = 30
    }
}
