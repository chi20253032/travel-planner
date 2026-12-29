package com.example.core.platform

import com.example.domain.TicketCode

/** The dark and light dots of a code, without the empty edge around it. */
class TicketDots(val width: Int, val height: Int, private val dark: BooleanArray) {
    operator fun get(x: Int, y: Int): Boolean = dark[y * width + x]
}

/** Draws the code anew. Null when what it says does not fit its kind. */
expect fun platformTicketDots(code: TicketCode): TicketDots?

/** Finds the code of a ticket in a picture file. Takes a moment: not for the thread that draws. */
expect fun platformReadTicket(picture: ByteArray): TicketCode?
