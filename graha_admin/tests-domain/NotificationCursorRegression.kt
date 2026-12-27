package com.example.core.notifications

fun main() {
    val c=NotificationCursor()
    check(c.newIds(listOf("old")).isEmpty())
    check(c.newIds(listOf("old","online"))==setOf("online"))
    check(c.newIds(listOf("old","online","walkin"))==setOf("walkin"))
    check(c.newIds(listOf("old","online","walkin")).isEmpty())
    check(c.newIds(listOf("old","online")).isEmpty())
    check(c.newIds(listOf("old","online","walkin")).isEmpty())
    check(c.newIds(listOf("old","online","walkin","new1","new2"))==setOf("new1","new2"))
    c.reset()
    check(c.newIds(listOf("old","online","walkin","new1","new2")).isEmpty())
    check(c.newIds(listOf("old","online","walkin","new1","new2","new3"))==setOf("new3"))
    println("PASS: 9 notification cursor checks (baseline, new booking, walk-in, dedup, reset).")
}
