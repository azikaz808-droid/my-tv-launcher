package ru.azik.mytvlauncher.data

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Снимает личную ленту с главного экрана NoDpiTube через службу доступности.
 *
 * Официального API у персональных рекомендаций нет, приватные файлы приложения
 * недоступны без root, зато главный экран NoDpiTube — это WebView, и все тексты
 * карточек (название, канал, просмотры, длительность) отдаются в дереве доступности.
 * Служба `RemoteInputService` вызывает [capture] на каждом обновлении окна этого
 * приложения; результат складывается в кэш нашего виджета.
 */
object YouTubeFeedScanner {

    private const val TAG = "SmartTubeFeed"
    const val PACKAGE = "com.youtube.commensal"

    private const val CAPTURE_INTERVAL_MS = 4_000L
    private const val MIN_ITEMS = 2

    private val metaLine = Regex("•\\s*\\d[\\d\\s.,]*\\s*(тыс\\.|млн|млрд|views|просмотр)", RegexOption.IGNORE_CASE)
    private val viewsLine = Regex("\\d[\\d\\s.,]*\\s*(тыс\\.|млн|млрд)?\\s*(просмотр|views)", RegexOption.IGNORE_CASE)
    private val durationRe = Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")

    private val uiLabels = setOf(
        "Рекомендованные", "Недавно опубликованные", "Популярное", "Тренды", "Подписки",
        "Библиотека", "История", "Смотреть позже", "Понравившиеся", "Мои подписки",
        "Поиск", "Настройки", "Войти", "Выйти", "YouTube", "Главная", "Найти",
        "Продолжить просмотр", "Пропустить", "Реклама", "Спонсор", "Live",
    )

    @Volatile
    private var lastCaptureAt = 0L
    private var misses = 0

    @Volatile
    var lastWindowClass: String? = null
        private set

    /** Служба доступности сообщает класс окна NoDpiTube на каждом событии. */
    fun noteWindow(className: String?) {
        if (!className.isNullOrBlank()) lastWindowClass = className
    }

    /** Класс активности NoDpiTube, на которой сейчас игрок, а не главная. */
    fun looksLikePlayer(): Boolean =
        lastWindowClass?.contains("playback", ignoreCase = true) == true

    // ── автоклик по карточке результата поиска ────────────────────────────────

    private val pendingTitle = java.util.concurrent.atomic.AtomicReference<String?>(null)

    @Volatile
    private var pendingUntil = 0L

    @Volatile
    private var pendingClicks = 0

    /** Запоминает ролик, который нужно найти на открытом экране поиска NoDpiTube. */
    fun rememberPendingTitle(title: String) {
        if (title.isBlank()) return
        pendingTitle.set(normalize(title))
        pendingUntil = System.currentTimeMillis() + 12_000L
        pendingClicks = 0
        Log.i(TAG, "pending click: ${title.take(60)}")
    }

    /**
     * Ищет в дереве NoDpiTube карточку с нужным названием и жмёт её.
     *
     * Leanback-экран NoDpiTube реагирует на клик по карточке только когда она
     * уже видна, а сначала показывает экран подсказок поиска — поэтому попыток
     * несколько, а снимаем задачу только когда открылся плеер.
     */
    fun tryClickPending(service: AccessibilityService) {
        val want = pendingTitle.get() ?: return
        if (looksLikePlayer()) {
            pendingTitle.set(null)
            Log.i(TAG, "player opened, pending cleared")
            return
        }
        if (System.currentTimeMillis() > pendingUntil) {
            pendingTitle.set(null)
            return
        }
        val root = service.rootInActiveWindow ?: return
        if (root.packageName?.toString() != PACKAGE) {
            root.recycle()
            return
        }
        val node = findMatch(root, want)
        val clicked = node != null && clickSelfOrParent(node)
        if (node != null) node.recycle()
        root.recycle()
        if (clicked) {
            pendingClicks++
            Log.i(TAG, "click #$pendingClicks: ${want.take(60)}")
            if (pendingClicks >= 4) pendingTitle.set(null)
        }
    }

    private fun findMatch(node: AccessibilityNodeInfo, want: String): AccessibilityNodeInfo? {
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (matches(text, want) || matches(desc, want)) return node
        for (index in 0 until node.childCount) {
            val child = runCatching { node.getChild(index) }.getOrNull() ?: continue
            val found = findMatch(child, want)
            if (found != null) return found
            child.recycle()
        }
        return null
    }

    private fun clickSelfOrParent(start: AccessibilityNodeInfo): Boolean {
        var node: AccessibilityNodeInfo? = start
        var depth = 0
        while (node != null && depth < 6) {
            if (node.isClickable) {
                // Leanback-карточки сначала получают фокус, потом активируются.
                node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
                if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            val parent = node.parent
            if (node !== start) node.recycle()
            node = parent
            depth++
        }
        node?.recycle()
        start.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
        return start.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun matches(raw: String, want: String): Boolean {
        if (raw.length < 16) return false
        val text = normalize(raw).trimEnd('…', '.', ' ')
        if (text == want) return true
        if (text.length >= 24 && want.startsWith(text)) return true
        return want.length >= 24 && text.startsWith(want)
    }

    private fun normalize(value: String): String =
        value.lowercase().replace(Regex("\\s+"), " ").trim()

    fun capture(service: AccessibilityService) {
        val now = System.currentTimeMillis()
        if (now - lastCaptureAt < CAPTURE_INTERVAL_MS) return

        val root = service.rootInActiveWindow
        if (root == null) {
            if (misses < 3) {
                Log.w(TAG, "rootInActiveWindow == null (нужен FLAG_RETRIEVE_INTERACTIVE_WINDOWS)")
                misses++
            }
            return
        }
        val packageName = root.packageName?.toString()
        if (packageName != PACKAGE) {
            if (misses < 3) {
                Log.w(TAG, "active window belongs to $packageName, not NoDpiTube")
                misses++
            }
            root.recycle()
            return
        }
        lastWindowClass = root.className?.toString() ?: lastWindowClass

        val texts = ArrayList<String>(160)
        collectTexts(root, texts, 0)
        root.recycle()
        if (texts.isEmpty()) return

        val items = pairEntries(texts)
        Log.d(TAG, "texts=${texts.size} items=${items.size} first=${texts.take(6)}")
        if (items.size < MIN_ITEMS) return
        lastCaptureAt = now
        SmartTubeFeedProvider.saveCaptured(service, items)
        Log.i(TAG, "captured ${items.size} рекомендаций с главной NoDpiTube")
    }

    private fun collectTexts(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 40) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val value = text.ifBlank { desc }
        if (value.isNotBlank() && value.length < 200) {
            if (out.isEmpty() || out.last() != value) out.add(value)
        }
        for (index in 0 until node.childCount) {
            val child = runCatching { node.getChild(index) }.getOrNull() ?: continue
            collectTexts(child, out, depth + 1)
            child.recycle()
        }
    }

    /**
     * В дереве карточка выглядит как «заголовок», «канал • N просмотров • когда»,
     * (иногда) «длительность». Пары собираем по мета-строке; всё остальное — подписи UI.
     */
    private fun pairEntries(texts: List<String>): List<YtVideo> {
        val result = LinkedHashMap<String, YtVideo>()
        for (index in texts.indices) {
            val meta = texts[index]
            if (!metaLine.containsMatchIn(meta) && !viewsLine.containsMatchIn(meta)) continue
            if (meta.contains(" • ").not() && meta.length > 60) continue

            val title = (index - 1 downTo maxOf(0, index - 3))
                .map { texts[it] }
                .firstOrNull { candidate -> isTitle(candidate) }
                ?: continue

            val duration = (index + 1..minOf(texts.lastIndex, index + 3))
                .map { texts[it] }
                .firstOrNull { durationRe.matches(it) }
                .orEmpty()

            val author = meta.substringBefore(" • ").trim()
            val views = meta.substringAfter(" • ", "").substringBefore(" • ").trim()
            val key = title.lowercase()
            result[key] = YtVideo(
                id = "",
                title = title,
                author = author,
                thumbnail = "",
                published = 0L,
                views = views,
                duration = duration,
            )
        }
        return result.values.take(10)
    }

    private fun isTitle(candidate: String): Boolean {
        if (candidate.length < 10) return false
        if (uiLabels.any { it.equals(candidate, ignoreCase = true) }) return false
        if (durationRe.matches(candidate)) return false
        if (metaLine.containsMatchIn(candidate) || viewsLine.containsMatchIn(candidate)) return false
        return candidate.any { it.isLetter() }
    }
}
