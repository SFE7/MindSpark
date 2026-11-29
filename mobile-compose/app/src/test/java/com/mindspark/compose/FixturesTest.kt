package com.mindspark.compose

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FixturesTest {

    private val expectedFixtures = listOf(
        "user.json",
        "room.json",
        "rooms_list.json",
        "idea.json",
        "category.json",
        "comment_with_replies.json",
        "drawing_pen.json",
        "drawing_highlighter.json",
        "drawing_rectangle.json",
        "drawing_circle.json",
        "drawing_triangle.json",
        "ws_auth_success.json",
        "ws_presence.json",
        "ws_ping.json",
        "ws_cursor_move.json",
        "ws_cursor_leave.json",
        "ws_card_move.json",
        "ws_stroke_points.json",
        "ws_drawing_move.json",
        "ws_object_locked.json",
        "ws_object_unlocked.json",
        "ws_idea_created.json",
        "ws_idea_updated.json",
        "ws_idea_deleted.json",
        "ws_drawing_created.json",
        "ws_drawing_updated.json",
        "ws_drawing_deleted.json",
        "ws_comment_created.json",
        "ws_comment_updated.json",
        "ws_comment_deleted.json",
        "ws_category_created.json",
        "ws_category_updated.json",
        "ws_category_deleted.json"
    )

    private val expectedV2Fixtures = listOf(
        "notification_list.json",
        "notification_item.json",
        "snapshot_summary.json",
        "snapshot_detail.json",
        "plan.json",
        "subscription_me.json",
        "billing_record.json",
        "payment_config_polar.json",
        "payment_config_simulated.json",
        "checkout_response_polar.json",
        "checkout_confirm_activated.json",
        "checkout_confirm_pending.json",
        "ai_usage.json",
        "ai_generate_ideas.json",
        "ai_improve.json",
        "ai_group.json",
        "ai_action_plan.json",
        "ai_risks.json",
        "ai_compare.json",
        "ai_summarize.json",
        "vote_pool_open.json",
        "vote_pool_closed.json",
        "media_upload.json",
        "room_media_bundle.json",
        "canvas_image.json",
        "ws_vote_pool_updated.json",
        "ws_idea_attachment_added.json",
        "ws_idea_attachment_removed.json",
        "ws_canvas_image_added.json",
        "ws_canvas_image_updated.json",
        "ws_canvas_image_deleted.json",
        "error_room_limit.json",
        "error_participant_limit.json",
        "error_room_closed_409.json",
        "error_vote_budget.json",
        "error_ai_daily_limit.json",
        "error_ai_provider_busy.json",
        "error_backend_409_no_code.json",
        "error_backend_403_no_code.json",
        "error_payment_not_completed.json",
        "error_media_unsupported.json",
        "error_gateway_503.json"
    )

    @Test
    fun allExpectedFixturesExistAndAreValidJson() {
        val dir = if (File("src/test/resources/fixtures").exists()) {
            File("src/test/resources/fixtures")
        } else {
            File("app/src/test/resources/fixtures")
        }

        assertTrue("Fixtures directory should exist at ${dir.absolutePath}", dir.exists() && dir.isDirectory)

        val files = dir.listFiles { _, name -> name.endsWith(".json") } ?: emptyArray()
        val fileNames = files.map { it.name }.toSet()

        for (expected in expectedFixtures) {
            assertTrue("Expected fixture file missing: $expected", fileNames.contains(expected))
        }

        for (file in files) {
            assertValidJsonFile(file)
        }
    }

    @Test
    fun allExpectedV2FixturesExistAndAreValidJson() {
        val dir = if (File("src/test/resources/fixtures/v2").exists()) {
            File("src/test/resources/fixtures/v2")
        } else {
            File("app/src/test/resources/fixtures/v2")
        }

        assertTrue("V2 fixtures directory should exist at ${dir.absolutePath}", dir.exists() && dir.isDirectory)

        val files = dir.listFiles { _, name -> name.endsWith(".json") } ?: emptyArray()
        val fileNames = files.map { it.name }.toSet()

        for (expected in expectedV2Fixtures) {
            assertTrue("Expected v2 fixture file missing: $expected", fileNames.contains(expected))
        }

        for (file in files) {
            assertValidJsonFile(file)
        }
    }

    private fun assertValidJsonFile(file: File) {
        val content = file.readText().trim()
        assertTrue("Fixture file is empty: ${file.name}", content.isNotEmpty())
        val element = Json.parseToJsonElement(content)
        val isValid = when (element) {
            is JsonObject -> element.isNotEmpty()
            is JsonArray -> element.isNotEmpty()
            else -> false
        }
        assertTrue("Fixture ${file.name} must be a non-empty JSON object or array", isValid)
    }

    @Test
    fun testFixturesHelperLoadsResourceStream() {
        val json = fixture("user.json")
        assertTrue("Expected non-empty fixture content", json.isNotEmpty())
        val element = Json.parseToJsonElement(json)
        assertTrue("Expected JsonObject for user.json", element is JsonObject)
    }
}
