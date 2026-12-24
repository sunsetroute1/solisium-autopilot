package com.solisium.core.statcalc

object EquipmentCatalog {
    data class Slot(val id: String, val label: String)

    val slots: List<Slot> = listOf(
        Slot("mainHand", "Main-hand"),
        Slot("offHand", "Off-hand"),
        Slot("helmet", "Helmet"),
        Slot("chest", "Chest"),
        Slot("gloves", "Gloves"),
        Slot("pants", "Pants"),
        Slot("boots", "Boots"),
        Slot("necklace", "Necklace"),
        Slot("bracelet", "Bracelet"),
        Slot("ring1", "Ring 1"),
        Slot("ring2", "Ring 2"),
        Slot("belt", "Belt"),
        Slot("cloak", "Cloak"),
    )

    fun labelFor(slotId: String): String = slots.find { it.id == slotId }?.label ?: slotId

    fun emptyEquipment(): List<EquipmentItem> = slots.map { slot ->
        EquipmentItem(
            slot = slot.id,
            name = "",
            enabled = true,
            baseStats = emptyMap(),
            traits = emptyMap(),
            attributeBonuses = emptyMap(),
            skillBonuses = emptyMap(),
            conditionalEffects = emptyList(),
        )
    }
}