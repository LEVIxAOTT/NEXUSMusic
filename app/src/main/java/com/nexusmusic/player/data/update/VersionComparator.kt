package com.nexusmusic.player.data.update

import java.math.BigInteger

/**
 * Compares versions such as "1.0", "v1.2.3" and "2.0.0-beta.2".
 */
object VersionComparator {

    private val pattern =
        Regex("""^[vV]?(\d+(?:\.\d+)*)(?:-([0-9A-Za-z.\-]+))?(?:\+.*)?$""")

    private data class Version(
        val numbers: List<BigInteger>,
        val preRelease: List<String>
    )

    fun isValid(version: String): Boolean = parse(version) != null

    /** Positive when [first] is newer. Unreadable versions count as oldest. */
    fun compare(first: String, second: String): Int {
        val a = parse(first)
        val b = parse(second)

        if (a == null || b == null) {
            return (if (a == null) 0 else 1) - (if (b == null) 0 else 1)
        }

        for (i in 0 until maxOf(a.numbers.size, b.numbers.size)) {
            val result = a.numbers.getOrElse(i) { BigInteger.ZERO }
                .compareTo(b.numbers.getOrElse(i) { BigInteger.ZERO })
            if (result != 0) return result
        }

        // A final release is newer than its own pre-releases.
        if (a.preRelease.isEmpty() || b.preRelease.isEmpty()) {
            return (if (a.preRelease.isEmpty()) 1 else 0) -
                    (if (b.preRelease.isEmpty()) 1 else 0)
        }

        for (i in 0 until minOf(a.preRelease.size, b.preRelease.size)) {
            val x = a.preRelease[i]
            val y = b.preRelease[i]
            val xNumber = x.toBigIntegerOrNull()
            val yNumber = y.toBigIntegerOrNull()

            val result = when {
                xNumber != null && yNumber != null -> xNumber.compareTo(yNumber)
                xNumber != null -> -1
                yNumber != null -> 1
                else -> x.compareTo(y)
            }
            if (result != 0) return result
        }

        return a.preRelease.size.compareTo(b.preRelease.size)
    }

    private fun parse(version: String): Version? {
        val match = pattern.matchEntire(version.trim()) ?: return null

        return Version(
            numbers = match.groupValues[1].split('.').map { BigInteger(it) },
            preRelease = match.groupValues[2]
                .takeIf { it.isNotEmpty() }
                ?.split('.')
                ?: emptyList()
        )
    }
}