package com.dirac.mactrack.data.cart

import com.dirac.mactrack.data.food.Nutrients
import com.dirac.mactrack.data.food.PortionUnit
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.time.LocalDate
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

// Only for Android's task state. No file or database row survives closing the task.
// Leave space in the activity's saved-state transaction for navigation and form fields.
private const val MAX_STATE_BYTES = 256 * 1024
private const val FORMAT = 1

internal fun encodeCart(days: Map<LocalDate, List<CartItem>>): ByteArray? {
    if (days.isEmpty()) return null
    val bytes = ByteArrayOutputStream()
    DataOutputStream(GZIPOutputStream(bytes)).use { out ->
        out.writeInt(FORMAT)
        out.writeInt(days.size)
        for ((day, items) in days) {
            out.writeLong(day.toEpochDay())
            out.writeInt(items.size)
            for (item in items) with(out) {
                writeUTF(item.id)
                writeUTF(item.name)
                writeDouble(item.quantity)
                writeDouble(item.amount)
                writeUTF(item.unit)
                writeNutrients(item.nutrients)
                writeUTF(item.sourceType)
                writeBoolean(item.sourceId != null)
                item.sourceId?.let(::writeUTF)
                writeUTF(item.unitLabel)
                writeInt(item.units.size)
                for (unit in item.units) {
                    writeUTF(unit.label)
                    writeNutrients(unit.per)
                    writeBoolean(unit.grams != null)
                    unit.grams?.let(::writeDouble)
                }
            }
        }
    }
    return if (bytes.size() <= MAX_STATE_BYTES) bytes.toByteArray() else null
}

internal fun decodeCart(bytes: ByteArray): Map<LocalDate, List<CartItem>> =
    DataInputStream(GZIPInputStream(bytes.inputStream())).use { input ->
        require(input.readInt() == FORMAT)
        buildMap {
            repeat(input.readInt()) {
                val day = LocalDate.ofEpochDay(input.readLong())
                put(day, List(input.readInt()) { input.readItem() })
            }
        }
    }

private fun DataInputStream.readItem() = CartItem(
    id = readUTF(), name = readUTF(), quantity = readDouble(), amount = readDouble(),
    unit = readUTF(), nutrients = readNutrients(), sourceType = readUTF(),
    sourceId = if (readBoolean()) readUTF() else null, unitLabel = readUTF(),
    units = List(readInt()) {
        PortionUnit(readUTF(), readNutrients(), if (readBoolean()) readDouble() else null)
    }
)

private fun DataOutputStream.writeNutrients(n: Nutrients) {
    with(n) {
        writeDouble(kcal)
        writeDouble(protein)
        writeDouble(carb)
        writeDouble(fat)
        writeDouble(fiber)
        writeDouble(sugar)
        writeDouble(satFat)
        writeDouble(sodium)
        writeDouble(potassium)
        writeDouble(cholesterol)
        writeDouble(caffeine)
    }
}

private fun DataInputStream.readNutrients() = Nutrients(
    readDouble(), readDouble(), readDouble(), readDouble(), readDouble(), readDouble(),
    readDouble(), readDouble(), readDouble(), readDouble(), readDouble()
)
