package com.tomasalmeida.tactacounter.cv

import javax.imageio.ImageIO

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
