package com.vgleadsheets.model.setlist

/**
 * A musician's named, saved sequence of Songs. [createdAt] and [updatedAt] are epoch millis;
 * Setlists are listed most recently updated first.
 */
data class Setlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)
