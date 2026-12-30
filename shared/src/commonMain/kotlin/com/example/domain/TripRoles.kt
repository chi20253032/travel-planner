package com.example.domain

import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.RoomAllocation

/** Who sees to what: "切符はパパ". Pure. */
object TripRoles {
    private val COLON = Regex("^(.{1,12}?)\\s*[:：]\\s*(.+)$")
    private val ENGLISH = Regex("^(.+?)\\s+(?:by|for|->|→)\\s+(.{1,20})$", RegexOption.IGNORE_CASE)

    /** What was typed, split into the thing and the person when it names one of [people]. */
    fun split(typed: String, people: List<String>): Pair<String, String> {
        val text = typed.trim()
        fun person(raw: String) = people.firstOrNull { it.isNotBlank() && it.trim().equals(raw.trim(), ignoreCase = true) }
        people.filter { it.isNotBlank() }.sortedByDescending { it.length }.forEach { name ->
            val thing = text.removeSuffix(name).trimEnd()
            if (thing != text && (thing.endsWith("は") || thing.endsWith("→")) && thing.length > 1) {
                return thing.dropLast(1).trim() to name
            }
        }
        COLON.find(text)?.let { m -> person(m.groupValues[1])?.let { return m.groupValues[2].trim() to it } }
        COLON.find(text)?.let { m -> person(m.groupValues[2])?.let { return m.groupValues[1].trim() to it } }
        ENGLISH.find(text)?.let { m -> person(m.groupValues[2])?.let { return m.groupValues[1].trim() to it } }
        return text to ""
    }

    /** Everyone who has something to see to, with what is still open first. */
    fun byPerson(checklist: List<ChecklistItem>): List<Pair<String, List<ChecklistItem>>> =
        checklist.filter { it.assignee.isNotBlank() }.groupBy { it.assignee.trim() }
            .map { (person, things) -> person to things.sortedBy { it.isChecked } }
            .sortedByDescending { (_, things) -> things.count { !it.isChecked } }

    /** [names], such as "パパ、ママ", with [to] in the place of [from]. Names that only contain it stay as they are. */
    private fun renamed(names: String, from: String, to: String): String =
        names.replace(Regex("(?<=^|[,、・/&＆\\s])" + Regex.escape(from) + "(?=$|[,、・/&＆\\s])"), Regex.escapeReplacement(to))

    fun renamed(it: ExpenseRecord, from: String, to: String) =
        it.copy(paidByMember = renamed(it.paidByMember, from, to), splitForMembers = renamed(it.splitForMembers, from, to))
    fun renamed(it: ChecklistItem, from: String, to: String) = it.copy(assignee = renamed(it.assignee, from, to))
    fun renamed(it: RoomAllocation, from: String, to: String) = it.copy(members = renamed(it.members, from, to))
}
