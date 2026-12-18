package com.coffeepeek.admin.utils

const val COFFEEPEEK_SHARE_TEXT =
    "Sharing a great app that brings together coffee shops and coffee lovers — check it out: https://coffeepeek.by"

expect object ShareHelper {
    fun shareText(text: String)
    fun shareImages(images: List<ByteArray>, text: String)
}
