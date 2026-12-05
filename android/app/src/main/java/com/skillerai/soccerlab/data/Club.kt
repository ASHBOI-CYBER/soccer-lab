package com.skillerai.soccerlab.data

// Your club (Profile tab). Only the model is ported: the Hat Trick Local search (ClubFinder) is dead code.
import kotlinx.serialization.Serializable

@Serializable
data class Club(
    val name: String,
    val town: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    /** Hat Trick Local org_key (null = typed by the player, or saved by the old Apple Maps picker). */
    val key: String? = null,
    val state: String? = null,
) {
    val id: String get() = key ?: (name.lowercase() + "|" + (town ?: ""))

    /** "Pittsburgh, PA" */
    val place: String get() = listOfNotNull(town, state).filter { it.isNotEmpty() }.joinToString(", ")

    /** "Lonestar Soccer Club" -> "LSC". Up to three letters for the crest. */
    val initials: String
        get() {
            val skip = setOf("the", "of", "and", "de", "la", "el", "&")
            val words = name.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it.lowercase() !in skip }
            val s = words.take(3).joinToString("") { it.first().toString().uppercase() }
            return s.ifEmpty { "FC" }
        }
}
