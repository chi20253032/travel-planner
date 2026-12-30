package com.example.domain

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.Member
import com.example.data.models.RoomAllocation
import com.example.data.models.UserAccount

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

    /** Whether [name] is only what the app calls somebody who has not said their name, in any of its languages. */
    fun isNameless(name: String): Boolean = AppLanguage.entries.any { language ->
        AppLocalization.stringsFor(language).let { name.trim() in setOf(it.services.defaultRoleLeader, it.services.defaultRoleFamily, it.care.roleChild) }
    }

    fun isUsed(name: String, expenses: List<ExpenseRecord>, checklist: List<ChecklistItem>, rooms: List<RoomAllocation>): Boolean {
        val other = "\u0000"
        return expenses.any { renamed(it, name, other) != it } || checklist.any { renamed(it, name, other) != it } || rooms.any { renamed(it, name, other) != it }
    }

    /** Whoever uses the app, when the family has nobody of their name or role yet: without them costs are shared wrongly. */
    fun missing(account: UserAccount?, members: List<Member>): UserAccount? = account?.takeIf { who ->
        who.username.isNotBlank() && !isNameless(who.username) && members.none { it.name.trim() == who.username.trim() || it.role == who.familyRole }
    }

    fun avatarOf(role: String): String = when (role) {
        "パパ" -> "avatar_fox"
        "ママ" -> "avatar_rabbit"
        "子ども", "子" -> "avatar_bear"
        else -> "avatar_member"
    }

    /** [names], such as "パパ、ママ", with [to] in the place of [from]. Names that only contain it stay as they are. */
    private fun renamed(names: String, from: String, to: String): String =
        names.replace(Regex("(?<=^|[,、・/&＆\\s])" + Regex.escape(from) + "(?=$|[,、・/&＆\\s])"), Regex.escapeReplacement(to))

    fun renamed(it: ExpenseRecord, from: String, to: String) =
        it.copy(paidByMember = renamed(it.paidByMember, from, to), splitForMembers = renamed(it.splitForMembers, from, to))
    fun renamed(it: ChecklistItem, from: String, to: String) = it.copy(assignee = renamed(it.assignee, from, to))
    fun renamed(it: RoomAllocation, from: String, to: String) = it.copy(members = renamed(it.members, from, to))
}
