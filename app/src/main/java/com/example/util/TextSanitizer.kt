package com.example.util

/**
 * Removes unpaired UTF-16 surrogates (for example emojis split in half by String.take)
 * so UTF-8 encoders never fail with MalformedInputException: Input length = 1.
 */
fun String.stripInvalidSurrogates(): String {
    if (isEmpty()) return this
    var hasLoneSurrogate = false
    var i = 0
    while (i < length) {
        val c = this[i]
        if (Character.isHighSurrogate(c)) {
            if (i + 1 < length && Character.isLowSurrogate(this[i + 1])) {
                i += 2
            } else {
                hasLoneSurrogate = true
                break
            }
        } else if (Character.isLowSurrogate(c)) {
            hasLoneSurrogate = true
            break
        } else {
            i += 1
        }
    }
    if (!hasLoneSurrogate) return this

    val sb = StringBuilder(length)
    i = 0
    while (i < length) {
        val c = this[i]
        when {
            Character.isHighSurrogate(c) -> {
                if (i + 1 < length && Character.isLowSurrogate(this[i + 1])) {
                    sb.append(c)
                    sb.append(this[i + 1])
                    i += 2
                } else {
                    i += 1
                }
            }
            Character.isLowSurrogate(c) -> {
                i += 1
            }
            else -> {
                sb.append(c)
                i += 1
            }
        }
    }
    return sb.toString()
}

/**
 * Truncates safely by Unicode code points so surrogate-pair emojis are never split.
 */
fun String.safeTake(maxCodePoints: Int): String {
    val clean = stripInvalidSurrogates()
    if (maxCodePoints <= 0) return ""
    val totalCodePoints = clean.codePointCount(0, clean.length)
    if (totalCodePoints <= maxCodePoints) return clean
    val endIndex = clean.offsetByCodePoints(0, maxCodePoints)
    return clean.substring(0, endIndex)
}
