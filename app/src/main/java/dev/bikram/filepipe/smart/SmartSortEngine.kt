package dev.bikram.filepipe.smart

import java.io.File

/** One file with the decision made for it. */
data class Planned(val file: File, val decision: Decision)

/** Copies approved files and can undo the last batch. Never deletes originals. */
object SmartSortEngine {

    fun plan(sourceDir: File, classifier: SmartClassifier): List<Planned> =
        (sourceDir.listFiles() ?: emptyArray())
            .filter { it.isFile && !it.name.startsWith(".") }
            .sortedBy { it.name }
            .map { Planned(it, classifier.classify(it.name)) }

    /** Copies each file into destRoot/folder. Returns (source, copy) pairs. */
    fun copyAll(items: List<Planned>, destRoot: File): List<Pair<File, File>> {
        val done = mutableListOf<Pair<File, File>>()
        for (item in items) {
            val move = item.decision as? Decision.Move ?: continue
            val dir = File(destRoot, move.folder).also { it.mkdirs() }
            val target = uniqueTarget(dir, item.file.name)
            item.file.copyTo(target, overwrite = false)
            target.setLastModified(item.file.lastModified())
            if (target.length() == item.file.length()) done += item.file to target
            else target.delete()
        }
        writeLog(destRoot, done)
        return done
    }

    /** Deletes only the copies made by the last batch (sizes must still match). */
    fun undoLast(destRoot: File): Int {
        val log = File(destRoot, LOG_NAME)
        if (!log.exists()) return 0
        var removed = 0
        for (line in log.readLines()) {
            val parts = line.split('\t')
            if (parts.size != 2) continue
            val src = File(parts[0]); val copy = File(parts[1])
            if (src.exists() && copy.exists() && copy.length() == src.length() && copy.delete()) removed++
        }
        log.delete()
        return removed
    }

    private fun writeLog(destRoot: File, done: List<Pair<File, File>>) {
        destRoot.mkdirs()
        File(destRoot, LOG_NAME).writeText(
            done.joinToString("\n") { "${it.first.absolutePath}\t${it.second.absolutePath}" }
        )
    }

    private fun uniqueTarget(dir: File, name: String): File {
        var target = File(dir, name)
        if (!target.exists()) return target
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (target.exists()) { target = File(dir, "$stem ($i)$ext"); i++ }
        return target
    }

    const val LOG_NAME = ".smartsort_last_batch.txt"
}
