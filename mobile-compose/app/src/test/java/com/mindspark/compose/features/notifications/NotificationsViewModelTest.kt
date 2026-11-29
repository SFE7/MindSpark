package com.mindspark.compose.features.notifications

import com.mindspark.compose.features.notifications.data.NotificationRepository
import com.mindspark.compose.features.notifications.model.NotificationItem
import com.mindspark.compose.features.notifications.model.NotificationList
import com.mindspark.compose.features.notifications.ui.NotificationsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun item(id: String, isRead: Boolean, actionUrl: String? = null) = NotificationItem(
        id = id,
        eventId = "e-$id",
        userId = "u1",
        eventType = "ROOM_CLOSED",
        title = "Title $id",
        message = "Msg $id",
        actionUrl = actionUrl,
        isRead = isRead,
        createdAt = "2026-11-29T15:00:00Z"
    )

    private class FakeNotificationRepository : NotificationRepository {
        var listResult = NotificationList(emptyList(), 0)
        var unreadResult = 0
        var unreadCalls = 0
        var failUnread = false
        var failMarkRead = false
        var failDelete = false

        override suspend fun list(limit: Int, unreadOnly: Boolean): NotificationList = listResult

        override suspend fun unreadCount(): Int {
            unreadCalls++
            if (failUnread) throw IOException("network down")
            return unreadResult
        }

        override suspend fun markRead(id: String): NotificationItem {
            if (failMarkRead) throw IOException("fail markRead")
            val existing = listResult.items.first { it.id == id }
            return existing.copy(isRead = true)
        }

        override suspend fun markAllRead() = Unit

        override suspend fun delete(id: String) {
            if (failDelete) throw IOException("fail delete")
        }
    }

    @Test
    fun `markRead on unread item decrements unread from 3 to 2 and marks item read`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply {
            listResult = NotificationList(
                items = listOf(item("1", isRead = false), item("2", isRead = true)),
                unreadCount = 3
            )
        }
        val vm = NotificationsViewModel(repo)
        vm.load()
        runCurrent()

        vm.markRead("1")
        runCurrent()

        assertEquals(2, vm.uiState.value.unread)
        assertTrue(vm.uiState.value.items.first { it.id == "1" }.isRead)
    }

    @Test
    fun `markRead on already-read item leaves unread unchanged`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply {
            listResult = NotificationList(
                items = listOf(item("1", isRead = true)),
                unreadCount = 2
            )
        }
        val vm = NotificationsViewModel(repo)
        vm.load()
        runCurrent()

        vm.markRead("1")
        runCurrent()

        assertEquals(2, vm.uiState.value.unread)
    }

    @Test
    fun `delete of read item leaves unread unchanged`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply {
            listResult = NotificationList(
                items = listOf(item("1", isRead = true), item("2", isRead = false)),
                unreadCount = 1
            )
        }
        val vm = NotificationsViewModel(repo)
        vm.load()
        runCurrent()

        vm.delete("1")
        runCurrent()

        assertEquals(1, vm.uiState.value.unread)
        assertEquals(1, vm.uiState.value.items.size)
    }

    @Test
    fun `failed markRead rolls back item and unread count`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply {
            listResult = NotificationList(
                items = listOf(item("1", isRead = false)),
                unreadCount = 3
            )
            failMarkRead = true
        }
        val vm = NotificationsViewModel(repo)
        vm.load()
        runCurrent()

        vm.markRead("1")
        runCurrent()

        assertEquals(3, vm.uiState.value.unread)
        assertFalse(vm.uiState.value.items.first().isRead)
    }

    @Test
    fun `startPolling twice leaves one loop and advances 65s for 3 unread requests`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply { unreadResult = 4 }
        val vm = NotificationsViewModel(repo)

        vm.startPolling()
        vm.startPolling()
        runCurrent()
        assertEquals(1, repo.unreadCalls)

        advanceTimeBy(65_000)
        runCurrent()
        assertEquals(3, repo.unreadCalls)

        vm.stopPolling()
    }

    @Test
    fun `polling continues after a failed request`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply {
            failUnread = true
            unreadResult = 2
        }
        val vm = NotificationsViewModel(repo)

        vm.startPolling()
        runCurrent()
        assertEquals(1, repo.unreadCalls)

        repo.failUnread = false
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(2, repo.unreadCalls)
        assertEquals(2, vm.uiState.value.unread)

        vm.stopPolling()
    }

    @Test
    fun `onItemClick with room actionUrl sets navigateTo and navigated clears it`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply {
            listResult = NotificationList(
                items = listOf(item("1", isRead = false, actionUrl = "/room/abc")),
                unreadCount = 1
            )
        }
        val vm = NotificationsViewModel(repo)
        vm.load()
        runCurrent()

        vm.onItemClick(vm.uiState.value.items.first())
        runCurrent()

        assertEquals("room/abc", vm.navigateTo.value)
        vm.navigated()
        assertNull(vm.navigateTo.value)
    }

    @Test
    fun `reset empties state and stops polling`() = runTest(testDispatcher) {
        val repo = FakeNotificationRepository().apply {
            listResult = NotificationList(items = listOf(item("1", isRead = false)), unreadCount = 5)
            unreadResult = 5
        }
        val vm = NotificationsViewModel(repo)
        vm.load()
        vm.startPolling()
        runCurrent()
        val callsBeforeReset = repo.unreadCalls

        vm.reset()
        advanceTimeBy(65_000)
        runCurrent()

        assertTrue(vm.uiState.value.items.isEmpty())
        assertEquals(0, vm.uiState.value.unread)
        assertNull(vm.navigateTo.value)
        assertEquals(callsBeforeReset, repo.unreadCalls)
    }
}
