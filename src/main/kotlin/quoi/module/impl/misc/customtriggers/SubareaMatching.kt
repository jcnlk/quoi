package quoi.module.impl.misc.customtriggers

private val subareaPrefix = Regex("(?U)^[\uE067\uE020]\\s+")

internal fun String.subareaName() = trim().replaceFirst(subareaPrefix, "")
