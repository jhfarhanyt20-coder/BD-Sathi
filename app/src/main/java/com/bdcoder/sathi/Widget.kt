package com.bdcoder.sathi

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Schedule
import java.time.LocalDateTime

/** Home screen widget: the next medicine (time, name, who) and how many are left today. */
class Widget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Store.init(context)
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        /** Title and second line for the widget (unit-tested). */
        fun texts(data: SathiData, now: LocalDateTime, bangla: Boolean): Pair<String, String> {
            fun t(b: String, e: String) = if (bangla) b else e
            val today = now.toLocalDate()
            val left = data.profiles.flatMap { p -> Schedule.day(data, p.id, today, now) }
                .filter { it.state == Schedule.State.DUE || it.state == Schedule.State.LATER || it.state == Schedule.State.MISSED }
            // the soonest dose still to come (or due now), across everyone
            val next = data.profiles.flatMap { p -> Schedule.day(data, p.id, today, now).map { p to it } }
                .filter { it.second.state == Schedule.State.DUE || it.second.state == Schedule.State.LATER }
                .minByOrNull { it.second.time }
            if (next == null) {
                return if (data.medicines.isEmpty()) t("BD সাথী", "BD Sathi") to t("ওষুধ যোগ করতে চাপুন", "Tap to add a medicine")
                else t("আজকের সব ওষুধ শেষ ✓", "All done for today ✓") to
                    t("বাকি নেই", "Nothing left") + if (left.isNotEmpty()) t(" · মিস ${L.digits(left.size.toString(), true)}", " · ${left.size} missed") else ""
            }
            val (person, dose) = next
            val who = if (person.name == "নিজে") "" else " · ${person.name}"
            val title = "${L.time(dose.time, bangla)}  ${dose.medicine.name}"
            val line = t("পরের ওষুধ", "Next") + who + " · " + t("আজ বাকি ${L.digits(left.size.toString(), true)}টা", "${left.size} left today")
            return title to line
        }

        fun views(context: Context): RemoteViews {
            val data = Store.current
            val (title, line) = texts(data, LocalDateTime.now(), data.bangla)
            return RemoteViews(context.packageName, R.layout.widget_today).apply {
                setTextViewText(R.id.widget_title, title)
                setTextViewText(R.id.widget_line, line)
                setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 41,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE))
            }
        }

        /** Call after anything changes (a dose marked, a medicine saved). */
        fun refresh(context: Context) {
            runCatching {
                val m = AppWidgetManager.getInstance(context)
                val ids = m.getAppWidgetIds(ComponentName(context, Widget::class.java))
                if (ids.isNotEmpty()) m.updateAppWidget(ids, views(context))
            }
        }
    }
}
