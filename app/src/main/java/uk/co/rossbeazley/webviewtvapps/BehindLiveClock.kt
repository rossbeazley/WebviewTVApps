package uk.co.rossbeazley.webviewtvapps

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone

data class ClockEvent(
    val behindLiveEdge: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

interface ClockStateSource {
    val clockState: StateFlow<ClockEvent>
}

class BehindLiveClockPresenter(
    source: ClockStateSource,
    private val view: ClockView
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val format = SimpleDateFormat("HH:mm").apply {
        timeZone = TimeZone.getTimeZone("Europe/London")
    }
    private var lastShown: String? = null

    init {
        scope.launch {
            source.clockState.collect(::render)
        }
    }

    private fun render(event: ClockEvent) {
        lastShown = event.takeIf { it.behindLiveEdge }
                ?.let { format.format(Date(it.timestampMs)) }
                ?.also {
                    if (it == lastShown) return
                    view.show(it)
                }
                ?: run { view.hide(); null }
    }
}
