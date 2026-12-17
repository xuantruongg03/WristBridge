package io.github.xuantruongg03.wristbridge

/** Only the two Classic channels used by the Xiaomi profile in OronBox. */
internal enum class RfcommRoute(val title: String, val channel: Int? = null) {
    SPP("UUID SPP"), PORT_5("Kênh 5", 5), PORT_1("Kênh 1", 1)
}

internal fun interface RfcommConnector {
    fun open(id: String, record: (String) -> Unit): SessionLink
    fun openDirect(id: String, route: RfcommRoute, record: (String) -> Unit): SessionLink? = null
    suspend fun refreshServices(id: String, record: (String) -> Unit) = Unit
    fun preferred(id: String): RfcommRoute = RfcommRoute.SPP
    fun remember(id: String, route: RfcommRoute) = Unit
}

/** One plan per connection. Never switch endpoints because of an auth or install error. */
internal class RfcommRoutes(s5: Boolean, preferred: RfcommRoute) {
    val delays = if (s5) intArrayOf(1, 1, 3, 6) else intArrayOf(1, 4, 6)
    val limit get() = delays.size + 1
    private val remaining = if (s5) (listOf(preferred) + RfcommRoute.entries).distinct().toMutableList()
        else mutableListOf(RfcommRoute.SPP)
    var current = remaining.removeAt(0)
        private set
    private var refreshPending = false
    private var refreshed = false

    fun onOpenFailure() {
        current = remaining.removeFirstOrNull() ?: RfcommRoute.SPP
        refreshPending = true
    }

    suspend fun open(connector: RfcommConnector, id: String, log: (String) -> Unit): SessionLink {
        if (current != RfcommRoute.SPP) {
            log("RFCOMM tương thích · ${current.title}")
            connector.openDirect(id, current, log)?.let { return it }
            log("Android không hỗ trợ mở theo số kênh · Dùng UUID SPP")
            remaining.clear()
            current = RfcommRoute.SPP
        }
        if (refreshPending && !refreshed) {
            refreshed = true
            connector.refreshServices(id, log)
        }
        log("RFCOMM tương thích · ${current.title}")
        return connector.open(id, log)
    }
}
