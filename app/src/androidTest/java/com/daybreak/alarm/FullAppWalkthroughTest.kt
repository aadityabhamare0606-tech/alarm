package com.daybreak.alarm

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.daybreak.alarm.alarm.AlarmScheduler
import com.daybreak.alarm.data.Alarm
import com.daybreak.alarm.data.Mission
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks through the whole app like a real user, on a real (emulated) phone,
 * and saves a screenshot of every screen to /data/local/tmp/shots.
 */
@RunWith(AndroidJUnit4::class)
class FullAppWalkthroughTest {

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val ctx = inst.targetContext
    private val pkg = ctx.packageName
    private var shot = 0

    private fun snap(name: String) {
        Thread.sleep(900) // let animations settle
        shot++
        device.executeShellCommand("screencap -p /data/local/tmp/shots/%02d_%s.png".format(shot, name))
    }

    private fun waitFor(sel: BySelector, ms: Long = 8_000): UiObject2? = device.wait(Until.findObject(sel), ms)

    private fun must(sel: BySelector, what: String, ms: Long = 8_000): UiObject2 =
        waitFor(sel, ms).also { assertNotNull("Not found: $what", it) }!!

    /** Swipe the page (low on the screen, away from the time wheels) until [sel] shows up. */
    private fun scrollTo(sel: BySelector): UiObject2? {
        repeat(8) {
            device.findObject(sel)?.let { return it }
            val w = device.displayWidth
            val h = device.displayHeight
            device.swipe(w / 2, (h * 0.82).toInt(), w / 2, (h * 0.38).toInt(), 25)
            Thread.sleep(500)
        }
        return device.findObject(sel)
    }

    @Test
    fun everyScreenWorks() {
        device.executeShellCommand("mkdir -p /data/local/tmp/shots")
        device.executeShellCommand("rm -f /data/local/tmp/shots/*")
        device.wakeUp()
        device.pressHome()

        ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(pkg)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        assertTrue("App did not open", device.wait(Until.hasObject(By.pkg(pkg).depth(0)), 15_000))

        // 1. One-screen setup (first launch)
        waitFor(By.text("Allow all"), 6_000)?.let {
            snap("setup")
            must(By.text("Later"), "Later on setup").click()
        }

        // 2. Empty home
        must(By.desc("Add"), "Add button")
        snap("home_empty")

        // 3. New alarm
        device.findObject(By.desc("Add")).click()
        must(By.text("Alarm"), "Alarm in + menu")
        snap("add_menu")
        device.findObject(By.text("Alarm")).click()
        must(By.text("Save"), "Save on alarm editor")
        snap("alarm_editor")
        device.findObject(By.text("More"))?.click()
        snap("alarm_editor_more")
        scrollTo(By.text("Save"))!!.click()
        must(By.textStartsWith("in "), "time until next alarm on home")
        snap("home_with_alarm")

        // 4. Reminder
        device.findObject(By.desc("Add")).click()
        must(By.text("Reminder"), "Reminder in + menu").click()
        must(By.clazz("android.widget.EditText"), "reminder text box").text = "Drink water"
        device.pressBack() // hide keyboard
        if (device.findObject(By.text("Save")) == null) device.pressBack()
        snap("reminder_editor")
        scrollTo(By.text("Save"))!!.click()
        must(By.text("Drink water"), "reminder on home")
        snap("home_with_reminder")

        // 5. Sleep sounds
        device.findObject(By.desc("Sleep")).click()
        must(By.desc("Play"), "Play button").click()
        must(By.desc("Stop"), "Stop button (sound playing)")
        snap("sleep_playing")
        device.findObject(By.text("Waves"))?.click()
        snap("sleep_waves")
        device.findObject(By.desc("Stop")).click()
        must(By.desc("Play"), "Play after stop")
        device.findObject(By.desc("Back")).click()

        // 6. Early Riser plan
        must(By.text("Wake up earlier"), "plan card").click()
        must(By.text("Early Riser"), "plan setup")
        snap("plan_setup")
        device.findObject(By.text("Gym"))?.click() ?: scrollTo(By.text("🏋 Gym"))?.click()
        scrollTo(By.text("Start tomorrow"))!!.click()
        must(By.text("Starts tomorrow"), "plan running on home")
        snap("home_with_plan")
        device.findObject(By.text("Starts tomorrow")).click()
        snap("plan_progress")
        must(By.desc("Back"), "back on plan").click()

        // 7. Settings
        must(By.desc("Settings"), "settings button").click()
        must(By.text("Settings"), "settings screen")
        snap("settings")
        scrollTo(By.text("Topics"))
        snap("settings_more")
        device.pressBack()

        // 8. Real alarm: ring with the screen off, answer, good morning
        val id = Graph.alarms.newId()
        Graph.settings.update { it.copy(why = "Gym", baselineMin = -1) }
        Graph.alarms.upsert(Alarm(id = id, hour = 5, minute = 0, mission = Mission.QUESTION, note = "Dentist 5pm"))
        device.pressHome()
        device.sleep()
        Thread.sleep(2_000)
        // Fire it exactly like Android's alarm clock does (a real ring, not a test ring).
        ctx.sendBroadcast(
            Intent(ctx, com.daybreak.alarm.alarm.AlarmReceiver::class.java)
                .setAction(com.daybreak.alarm.alarm.ACTION_FIRE)
                .putExtra(com.daybreak.alarm.alarm.EXTRA_ID, id)
                .putExtra(com.daybreak.alarm.alarm.EXTRA_KIND, com.daybreak.alarm.alarm.Kind.ALARM),
        )

        val up = must(By.text("I'm up"), "ringing screen", 40_000)
        snap("ringing")
        up.click()
        snap("question")

        // Answer until correct (we don't peek at the answer, like a sleepy user)
        var i = 0
        while (device.findObject(By.text("Good morning")) == null && i < 40) {
            val options = device.findObjects(By.clickable(true).pkg(pkg)).filter { o ->
                o.findObject(By.textContains("Snooze")) == null && o.visibleBounds.width() > device.displayWidth / 2
            }
            if (options.isNotEmpty()) options[i % options.size].click()
            Thread.sleep(1_400)
            i++
        }
        must(By.text("Good morning"), "good morning screen", 5_000)
        snap("good_morning")
        waitFor(By.textStartsWith("8:00"), 3_000)?.click()
        snap("good_morning_time_won")
        scrollTo(By.text("Done"))!!.click()

        // 9. Home after waking: Today check
        ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(pkg)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        must(By.text("Today: Gym"), "Today card after waking").click()
        must(By.text("Done"), "Today ticked")
        snap("home_today_done")

        // 10. Streak screen
        must(By.textStartsWith("🔥"), "streak chip").click()
        snap("streak")
        device.pressBack()
        snap("final_home")
    }
}
