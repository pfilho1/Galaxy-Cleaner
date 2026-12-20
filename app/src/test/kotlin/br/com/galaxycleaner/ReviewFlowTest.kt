package br.com.galaxycleaner

import android.app.AlertDialog
import android.os.Environment
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ListView
import android.widget.Spinner
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [PermissionEnvironmentShadow::class])
class ReviewFlowTest {
    private val created = mutableListOf<File>()
    @Before fun grantAccess() { StorageAccess.setGranted(true) }
    @After fun cleanup() { created.forEach { it.delete() }; StorageAccess.setGranted(false) }
    private fun fixture(name: String) = File(Environment.getExternalStorageDirectory(), "Download/$name").apply {
        parentFile!!.mkdirs(); writeText("test fixture, not user data")
        setLastModified(System.currentTimeMillis() - 60L * 86400000)
        created.add(this)
    }
    private fun views(view: View): List<View> = listOf(view) + if (view is ViewGroup) (0 until view.childCount).flatMap { views(view.getChildAt(it)) } else emptyList()
    private fun all(activity: MainActivity) = views(activity.window.decorView)
    private fun button(activity: MainActivity, title: String) = all(activity).filterIsInstance<Button>().first { it.text.toString() == title }
    private fun settle(condition: () -> Boolean) {
        val until = System.currentTimeMillis() + 8000
        do {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(20)
        } while (System.currentTimeMillis() < until)
        fail("A operação em segundo plano não terminou")
    }
    @Test fun noPermissionShowsExplanationAndCannotDelete() {
        StorageAccess.setGranted(false)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertFalse(button(activity, "Revisar exclusão").isEnabled)
        button(activity, "Permitir acesso aos arquivos").performClick()
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(dialog.isShowing)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }
    @Test fun cancellationKeepsFilesAndConfirmationDeletesOnlySelection() {
        val first = fixture("review-first.txt")
        val other = fixture("review-other.txt")
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        button(activity, "Analisar WhatsApp e Downloads").performClick()
        settle { all(activity).filterIsInstance<ListView>().single().adapter.count == 2 }
        val list = all(activity).filterIsInstance<ListView>().single()
        assertFalse(button(activity, "Revisar exclusão").isEnabled)
        val row = list.adapter.getView(0, null, list) as ViewGroup
        val check = views(row).filterIsInstance<CheckBox>().single()
        val chosen = if (check.contentDescription.toString().contains(first.name)) first else other
        val preserved = if (chosen == first) other else first
        check.isChecked = true
        button(activity, "Revisar exclusão").performClick()
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        assertTrue(chosen.exists())
        assertTrue(preserved.exists())
        button(activity, "Revisar exclusão").performClick()
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        settle { !chosen.exists() && list.adapter.count == 1 }
        assertTrue(preserved.exists())
        controller.pause().stop().destroy()
    }
    @Test fun changingFilterClearsSelection() {
        fixture("review-filter.txt")
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        button(activity, "Analisar WhatsApp e Downloads").performClick()
        val list = all(activity).filterIsInstance<ListView>().single()
        settle { list.adapter.count == 1 }
        val row = list.adapter.getView(0, null, list)
        views(row).filterIsInstance<CheckBox>().single().isChecked = true
        assertTrue(button(activity, "Revisar exclusão").isEnabled)
        all(activity).filterIsInstance<Spinner>().first().setSelection(1)
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(button(activity, "Revisar exclusão").isEnabled)
        controller.pause().stop().destroy()
    }
}
