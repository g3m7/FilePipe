package dev.bikram.filepipe.smart

/** Result of classifying one file name. */
sealed class Decision {
    data class Move(val folder: String) : Decision()
    data class Review(val reason: String) : Decision()
    object Keep : Decision()
}

/**
 * Classifies a file by its NAME using a folders.txt text file.
 * Pure Kotlin: no Android classes, so it can be unit tested on a computer.
 */
class SmartClassifier(configText: String) {
    private val people = linkedMapOf<String, List<String>>()
    private val docWords = mutableListOf<String>()
    private val topics = linkedMapOf<String, List<String>>()

    init {
        var section = ""
        for (raw in configText.lines()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length - 1).trim()
                continue
            }
            when (section) {
                "الأشخاص" -> parsePair(line)?.let { people[it.first] = it.second }
                "انواع المستندات" -> docWords += splitWords(line)
                "المواضيع" -> parsePair(line)?.let { topics[it.first] = it.second }
            }
        }
    }

    fun classify(fileName: String): Decision {
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot + 1).lowercase() else ""
        val name = normalize(stem)

        val matchedTopics = topics.filter { hasAny(name, it.value) }.keys.toList()
        val matchedPeople = people.filter { hasAny(name, it.value) }.keys.toList()

        if (matchedTopics.size > 1 || matchedPeople.size > 1) {
            return Decision.Review("more than one destination")
        }
        if (matchedTopics.size == 1) return Decision.Move(matchedTopics[0])
        if (matchedPeople.size == 1) {
            val person = matchedPeople[0]
            if (hasAny(name, docWords)) return Decision.Move("Documents/$person")
            if (ext in IMAGE_EXTENSIONS) return Decision.Move("Moments/$person")
        }
        return Decision.Keep
    }

    private fun hasAny(name: String, words: List<String>) =
        words.any { it.isNotBlank() && name.contains(normalize(it)) }

    private fun parsePair(line: String): Pair<String, List<String>>? {
        val idx = line.indexOf(':')
        if (idx <= 0) return null
        return line.substring(0, idx).trim() to splitWords(line.substring(idx + 1))
    }

    private fun splitWords(text: String) =
        text.split('،', ',').map { it.trim() }.filter { it.isNotEmpty() }

    companion object {
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic")

        /** Makes Arabic spelling variants comparable and ignores case and separators. */
        fun normalize(text: String): String =
            text.lowercase()
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
                .replace('ى', 'ي').replace('ة', 'ه')
                .replace(Regex("[_\\-\\s]+"), " ")
    }
}
