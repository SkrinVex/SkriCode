package su.SkrinVex.SkriCode.ui.editor

/**
 * Линейная история отмены/повтора для неизменяемых снимков [T].
 *
 * [onChange] вызывается после каждого изменения документа с его ПРЕДЫДУЩИМ состоянием.
 * Изменения, пришедшие быстрее [coalesceMs] друг за другом, склеиваются в один шаг —
 * так ввод текста в параметр блока отменяется целиком, а не по букве.
 */
class UndoHistory<T>(
    private val limit: Int = 100,
    private val coalesceMs: Long = 600,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()
    private var lastChangeAt = Long.MIN_VALUE / 2

    val canUndo get() = undoStack.isNotEmpty()
    val canRedo get() = redoStack.isNotEmpty()

    fun onChange(previous: T) {
        val now = clock()
        val coalesce = undoStack.isNotEmpty() && now - lastChangeAt < coalesceMs
        lastChangeAt = now
        redoStack.clear()
        if (coalesce) return
        undoStack.addLast(previous)
        while (undoStack.size > limit) undoStack.removeFirst()
    }

    /** Возвращает снимок, который нужно применить, или null если отменять нечего. */
    fun undo(current: T): T? {
        val target = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        lastChangeAt = Long.MIN_VALUE / 2 // следующее изменение после отмены — новый шаг
        return target
    }

    fun redo(current: T): T? {
        val target = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        lastChangeAt = Long.MIN_VALUE / 2
        return target
    }

    fun clear() {
        undoStack.clear(); redoStack.clear(); lastChangeAt = Long.MIN_VALUE / 2
    }
}
