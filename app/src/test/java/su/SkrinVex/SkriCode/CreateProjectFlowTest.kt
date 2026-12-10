package su.SkrinVex.SkriCode

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import su.SkrinVex.SkriCode.data.ProjectRepository

/**
 * Сквозной UI-тест: запускает MainActivity, создаёт проект через диалог
 * «Новый проект» и проверяет, что он сохранён на диск и открыт без падения.
 *
 * Один тест-метод намеренно: в Robolectric Compose-корни предыдущей Activity
 * могут остаться зарегистрированными и перехватить ввод в следующем тесте.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CreateProjectFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun createProject_fromHomeScreen_savesAndOpensIt() {
        val ctx = compose.activity.applicationContext

        compose.onNodeWithText("Нет проектов").assertIsDisplayed()
        compose.onNodeWithContentDescription("Новый проект").performClick()

        // Пустое имя — проект не создаётся, диалог остаётся открытым
        compose.onNodeWithText("Создать").performClick()
        compose.waitForIdle()
        assertTrue(ProjectRepository.list(ctx).isEmpty())
        compose.onNodeWithText("Название проекта").assertIsDisplayed()

        // Нормальное имя — проект создаётся и открывается
        compose.onNodeWithText("Название проекта").performTextInput("Моя игра")
        compose.onNodeWithText("Создать").performClick()
        compose.waitForIdle()

        val saved = ProjectRepository.list(ctx)
        assertEquals(1, saved.size)
        val p = saved.single()
        assertEquals("Моя игра", p.name)
        assertEquals(1, p.scenes.size)
        assertEquals(p.scenes.first().id, p.activeSceneId)
        assertEquals(1, p.scenes.first().scripts.size)
        assertEquals("Моя игра", ProjectRepository.load(ctx, p.id)?.name)

        // Диалог закрыт, открыт экран ресурсов проекта с его именем
        assertTrue(compose.onAllNodesWithText("Создать").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Моя игра").fetchSemanticsNodes().isNotEmpty())
    }
}
