package com.tomasalmeida.tactacounter.cv

import com.tomasalmeida.tactacounter.model.TactaColor
import javax.imageio.ImageIO

/** The manually counted per-color scores of a photo fixture. */
internal fun expectedScores(file: String): Map<TactaColor, Int> {
    val json = CheckNotNullFixture.resource("expected.json").readText()
    val body = Regex("\"${Regex.escape(file)}\"\\s*:\\s*\\{([^}]*)}")
        .find(json)?.groupValues?.get(1) ?: error("Missing expected scores for $file")
    return Regex("\"([a-z]+)\"\\s*:\\s*(\\d+)")
        .findAll(body)
        .associate { TactaColor.valueOf(it.groupValues[1].uppercase()) to it.groupValues[2].toInt() }
}

internal fun loadFixture(name: String): RgbaImage {
    val image = ImageIO.read(CheckNotNullFixture.resource(name))
    val bytes = ByteArray(image.width * image.height * 4)
    var target = 0
    for (y in 0 until image.height) for (x in 0 until image.width) {
        val argb = image.getRGB(x, y)
        bytes[target++] = (argb shr 16).toByte()
        bytes[target++] = (argb shr 8).toByte()
        bytes[target++] = argb.toByte()
        bytes[target++] = 0xFF.toByte()
    }
    return RgbaImage(image.width, image.height, bytes)
}

private object CheckNotNullFixture {
    fun resource(name: String) = requireNotNull(javaClass.getResource("/fixtures/$name"))
}
