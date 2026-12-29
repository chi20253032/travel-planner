package com.example.core.platform

import com.example.domain.TicketCode
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

actual fun platformReadTicket(picture: ByteArray): TicketCode? {
    val image = runCatching { ImageIO.read(ByteArrayInputStream(picture)) }.getOrNull() ?: return null
    return findTicketCode(image.getRGB(0, 0, image.width, image.height, null, 0, image.width), image.width, image.height)
}
