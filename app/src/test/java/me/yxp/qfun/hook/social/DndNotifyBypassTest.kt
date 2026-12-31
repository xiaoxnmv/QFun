package me.yxp.qfun.hook.social

import kotlinx.serialization.json.Json
import me.yxp.qfun.conf.DndNotifyConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DndNotifyBypassTest {

    private fun baseMsg(
        chatType: Int = DndNotifyRules.CHAT_TYPE_GROUP,
        peerUid: String = "10001",
        peerUin: String = "10001",
        senderUid: String = "u_200",
        senderUin: String = "20002",
        selfUid: String = "u_self",
        selfUin: String = "99999",
        sendType: Int = 0,
        msgId: Long = 10L,
        msgSeq: Long = 100L,
        isAtMe: Boolean = false,
        isReplyMe: Boolean = false,
        isGroupAnnouncement: Boolean = false
    ) = IncomingMsgMeta(
        chatType = chatType,
        peerUid = peerUid,
        peerUin = peerUin,
        senderUid = senderUid,
        senderUin = senderUin,
        selfUid = selfUid,
        selfUin = selfUin,
        sendType = sendType,
        msgId = msgId,
        msgSeq = msgSeq,
        msgTime = 1_700_000_000L,
        isAtMe = isAtMe,
        isReplyMe = isReplyMe,
        isGroupAnnouncement = isGroupAnnouncement,
        senderDisplayName = "Alice",
        peerDisplayName = "TestGroup",
        previewText = "hello"
    )

    @Test
    fun selfSentMessagesAreIgnored() {
        val cfg = DndNotifyConfig(
            enableFriendWhitelist = true,
            friendWhitelistUins = setOf("20002"),
            enableGroupWhitelist = true,
            groupWhitelistUins = setOf("10001"),
            enableAtMe = true,
            enableReplyMe = true,
            enableGroupAnnouncement = true
        )
        assertNull(DndNotifyRules.match(baseMsg(sendType = 1, isAtMe = true), cfg))
        assertNull(DndNotifyRules.match(baseMsg(senderUin = "99999", isReplyMe = true), cfg))
        assertNull(DndNotifyRules.match(baseMsg(senderUid = "u_self", isGroupAnnouncement = true), cfg))
    }

    @Test
    fun friendWhitelistMatchesOnlyC2cWhenEnabled() {
        val enabledCfg = DndNotifyConfig(
            enableFriendWhitelist = true,
            friendWhitelistUins = setOf("20002")
        )
        val disabledCfg = enabledCfg.copy(enableFriendWhitelist = false)

        val friendMsg = baseMsg(
            chatType = DndNotifyRules.CHAT_TYPE_C2C,
            peerUid = "u_200",
            peerUin = "20002"
        )
        val otherFriendMsg = friendMsg.copy(peerUin = "30003")
        val groupMsgBySamePerson = baseMsg(
            chatType = DndNotifyRules.CHAT_TYPE_GROUP,
            peerUin = "88888",
            senderUin = "20002"
        )

        assertEquals(NotifyMatchReason.FRIEND_WHITELIST, DndNotifyRules.match(friendMsg, enabledCfg))
        assertNull(DndNotifyRules.match(otherFriendMsg, enabledCfg))
        assertNull(DndNotifyRules.match(groupMsgBySamePerson, enabledCfg))
        assertNull(DndNotifyRules.match(friendMsg, disabledCfg))
    }

    @Test
    fun groupRulesRespectIndependentSwitches() {
        val baseOff = DndNotifyConfig(
            enableGroupWhitelist = false,
            groupWhitelistUins = setOf("10001"),
            enableGroupMemberWhitelist = false,
            groupMemberWhitelistUins = setOf("20002"),
            enableAtMe = false,
            enableReplyMe = false,
            enableGroupAnnouncement = false
        )

        assertNull(
            DndNotifyRules.match(
                baseMsg(isAtMe = true, isReplyMe = true, isGroupAnnouncement = true),
                baseOff
            )
        )
        assertEquals(
            NotifyMatchReason.GROUP_ANNOUNCEMENT,
            DndNotifyRules.match(baseMsg(isGroupAnnouncement = true), baseOff.copy(enableGroupAnnouncement = true))
        )
        assertEquals(
            NotifyMatchReason.AT_ME,
            DndNotifyRules.match(baseMsg(isAtMe = true), baseOff.copy(enableAtMe = true))
        )
        assertEquals(
            NotifyMatchReason.REPLY_ME,
            DndNotifyRules.match(baseMsg(isReplyMe = true), baseOff.copy(enableReplyMe = true))
        )
        assertEquals(
            NotifyMatchReason.GROUP_MEMBER_WHITELIST,
            DndNotifyRules.match(baseMsg(senderUin = "20002"), baseOff.copy(enableGroupMemberWhitelist = true))
        )
        assertEquals(
            NotifyMatchReason.GROUP_WHITELIST,
            DndNotifyRules.match(baseMsg(peerUin = "10001", senderUin = "55555"), baseOff.copy(enableGroupWhitelist = true))
        )
        assertNull(
            DndNotifyRules.match(baseMsg(peerUin = "77777", senderUin = "55555"), baseOff.copy(enableGroupWhitelist = true))
        )
    }

    @Test
    fun groupAnnouncementAndAtMeHaveHigherPriorityThanGroupWhitelist() {
        val cfg = DndNotifyConfig(
            enableGroupWhitelist = true,
            groupWhitelistUins = setOf("10001"),
            enableGroupMemberWhitelist = true,
            groupMemberWhitelistUins = setOf("20002"),
            enableAtMe = true,
            enableReplyMe = true,
            enableGroupAnnouncement = true
        )
        assertEquals(
            NotifyMatchReason.GROUP_ANNOUNCEMENT,
            DndNotifyRules.match(baseMsg(isGroupAnnouncement = true, isAtMe = true), cfg)
        )
        assertEquals(
            NotifyMatchReason.AT_ME,
            DndNotifyRules.match(baseMsg(isAtMe = true, isReplyMe = true), cfg)
        )
        assertEquals(
            NotifyMatchReason.REPLY_ME,
            DndNotifyRules.match(baseMsg(isReplyMe = true), cfg)
        )
        assertEquals(
            NotifyMatchReason.GROUP_MEMBER_WHITELIST,
            DndNotifyRules.match(baseMsg(senderUin = "20002"), cfg)
        )
    }

    @Test
    fun normalizeUinSetHandlesMixedSeparatorsAndJunk() {
        val parsed = DndNotifyRules.normalizeUinSet("12345, 67890，abc111\n222;333；12345  ")
        assertEquals(setOf("12345", "67890", "111", "222", "333"), parsed)
        assertTrue(DndNotifyRules.normalizeUinSet("   ,， ").isEmpty())
    }

    @Test
    fun cooldownTrackerEnforcesPerConversationCooldownAndMessageDedup() {
        var clock = 1_000L
        val tracker = DndNotifyCooldownTracker { clock }

        // First alert allowed
        assertTrue(tracker.tryAcquireAlertSlot(2, "10001", "10001", 1L, 10L, cooldownSeconds = 3))
        // Duplicate same msgId blocked even with different time inside dedup window
        clock = 5_000L
        assertFalse(tracker.tryAcquireAlertSlot(2, "10001", "10001", 1L, 10L, cooldownSeconds = 0))
        // Different message in same group blocked during 3s cooldown
        clock = 2_000L
        assertFalse(tracker.tryAcquireAlertSlot(2, "10001", "10001", 2L, 11L, cooldownSeconds = 3))
        // Different group is NOT blocked by first group's cooldown
        assertTrue(tracker.tryAcquireAlertSlot(2, "20002", "20002", 3L, 12L, cooldownSeconds = 3))
        // After cooldown elapses, new message in first group succeeds
        clock = 4_001L
        assertTrue(tracker.tryAcquireAlertSlot(2, "10001", "10001", 4L, 13L, cooldownSeconds = 3))
        // 0s cooldown still allows consecutive distinct messages immediately
        assertTrue(tracker.tryAcquireAlertSlot(2, "10001", "10001", 5L, 14L, cooldownSeconds = 0))
    }

    @Test
    fun cooldownTrackerDetectsRecentNativeNotification() {
        var clock = 10_000L
        val tracker = DndNotifyCooldownTracker { clock }
        tracker.recordNativeNotification(2, "10001", 500L)
        // Exact message match is deduplicated inside the window.
        assertTrue(tracker.wasRecentlyNativeNotified(2, "10001", 500L))
        // Different message seq in the same group must NOT be suppressed by seq=500.
        assertFalse(tracker.wasRecentlyNativeNotified(2, "10001", 501L))
        assertFalse(tracker.wasRecentlyNativeNotified(2, "20002", 500L))
        // When msgSeq is unknown (<= 0), conversation-level fallback still deduplicates.
        assertTrue(tracker.wasRecentlyNativeNotified(2, "10001", 0L))
        clock += DndNotifyCooldownTracker.NATIVE_DEDUP_WINDOW_MS + 1L
        assertFalse(tracker.wasRecentlyNativeNotified(2, "10001", 500L))
        assertFalse(tracker.wasRecentlyNativeNotified(2, "10001", 0L))
    }

    @Test
    fun bypassDecisionAndNativeNotifyRecordGuards() {
        assertTrue(DndNotifyRules.shouldAttemptBypass(globalDnd = true, chatMuted = false))
        assertTrue(DndNotifyRules.shouldAttemptBypass(globalDnd = false, chatMuted = true))
        assertFalse(DndNotifyRules.shouldAttemptBypass(globalDnd = false, chatMuted = false))
        assertFalse(DndNotifyRules.shouldAttemptBypass(globalDnd = false, chatMuted = null))

        assertTrue(DndNotifyRules.shouldRecordNativeNotify(true))
        assertFalse(DndNotifyRules.shouldRecordNativeNotify(false))
        assertFalse(DndNotifyRules.shouldRecordNativeNotify(null))

        assertFalse(DndNotifyRules.isSystemDndFilter(0)) // INTERRUPTION_FILTER_UNKNOWN
        assertFalse(DndNotifyRules.isSystemDndFilter(1)) // INTERRUPTION_FILTER_ALL
        assertTrue(DndNotifyRules.isSystemDndFilter(2))  // INTERRUPTION_FILTER_PRIORITY
        assertTrue(DndNotifyRules.isSystemDndFilter(3))  // INTERRUPTION_FILTER_NONE
        assertTrue(DndNotifyRules.isSystemDndFilter(4))  // INTERRUPTION_FILTER_ALARMS
    }

    @Test
    fun shouldSilenceOnlyWhenScreenUnlockedAndViewingSameChat() {
        val activeGroup = ActiveChatSnapshot(DndNotifyRules.CHAT_TYPE_GROUP, "10001", "10001")
        assertTrue(
            DndNotifyRules.shouldSilenceForActiveChat(
                msgChatType = DndNotifyRules.CHAT_TYPE_GROUP,
                msgPeerUid = "10001",
                msgPeerUin = "10001",
                isScreenOn = true,
                isKeyguardLocked = false,
                hasResumedHostActivity = true,
                activeChat = activeGroup,
                silentInSameChat = true
            )
        )
        assertFalse(
            DndNotifyRules.shouldSilenceForActiveChat(
                msgChatType = DndNotifyRules.CHAT_TYPE_GROUP,
                msgPeerUid = "10001",
                msgPeerUin = "10001",
                isScreenOn = false,
                isKeyguardLocked = false,
                hasResumedHostActivity = true,
                activeChat = activeGroup,
                silentInSameChat = true
            )
        )
        assertFalse(
            DndNotifyRules.shouldSilenceForActiveChat(
                msgChatType = DndNotifyRules.CHAT_TYPE_GROUP,
                msgPeerUid = "10001",
                msgPeerUin = "10001",
                isScreenOn = true,
                isKeyguardLocked = true,
                hasResumedHostActivity = true,
                activeChat = activeGroup,
                silentInSameChat = true
            )
        )
        assertFalse(
            DndNotifyRules.shouldSilenceForActiveChat(
                msgChatType = DndNotifyRules.CHAT_TYPE_GROUP,
                msgPeerUid = "99999",
                msgPeerUin = "99999",
                isScreenOn = true,
                isKeyguardLocked = false,
                hasResumedHostActivity = true,
                activeChat = activeGroup,
                silentInSameChat = true
            )
        )
        assertFalse(
            DndNotifyRules.shouldSilenceForActiveChat(
                msgChatType = DndNotifyRules.CHAT_TYPE_GROUP,
                msgPeerUid = "10001",
                msgPeerUin = "10001",
                isScreenOn = true,
                isKeyguardLocked = false,
                hasResumedHostActivity = true,
                activeChat = activeGroup,
                silentInSameChat = false
            )
        )
    }

    @Test
    fun groupMaskAndNativeSwitchValuesMatchVerifiedNtContract() {
        assertEquals(false, DndNotifyRules.isMutedGroupMaskName("NOTIFY"))
        assertEquals(false, DndNotifyRules.isMutedGroupMaskName("UNSPECIFIED"))
        assertEquals(true, DndNotifyRules.isMutedGroupMaskName("RECEIVE"))
        assertEquals(true, DndNotifyRules.isMutedGroupMaskName("ASSISTANT"))
        assertEquals(true, DndNotifyRules.isMutedGroupMaskName("SHIELD"))
        assertNull(DndNotifyRules.isMutedGroupMaskName(null))

        assertEquals(1, ImportantNotifySubSwitch.AT_ME.fallbackType)
        assertEquals(3, ImportantNotifySubSwitch.GROUP_NOTICE.fallbackType)
        assertEquals(9, ImportantNotifySubSwitch.REPLY_ME.fallbackType)
        assertEquals(1, NativeGroupImportantNotify.buildSwitchValue(true))
        assertEquals(0, NativeGroupImportantNotify.buildSwitchValue(false))
    }

    @Test
    fun configSerializationRoundTripAndDefaults() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = DndNotifyConfig(
            enableFriendWhitelist = true,
            friendWhitelistUins = setOf("111", "222"),
            enableGroupWhitelist = true,
            groupWhitelistUins = setOf("333"),
            enableGroupMemberWhitelist = true,
            groupMemberWhitelistUins = setOf("444"),
            enableAtMe = false,
            enableReplyMe = true,
            enableGroupAnnouncement = false,
            enableSound = false,
            enableVibrate = true,
            cooldownSeconds = 12,
            silentInSameChat = false,
            nativeImportantTargetGroups = setOf("333", "555"),
            nativeImportantAtMe = true,
            nativeImportantReplyMe = false,
            nativeImportantGroupNotice = true
        )
        val encoded = json.encodeToString(DndNotifyConfig.serializer(), original)
        val decoded = json.decodeFromString(DndNotifyConfig.serializer(), encoded)
        assertEquals(original, decoded)

        val fromEmpty = json.decodeFromString(DndNotifyConfig.serializer(), """{"unknownField":123}""")
        assertEquals(DndNotifyConfig(), fromEmpty)
    }
}
