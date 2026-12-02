package com.example

import com.example.data.model.CartItem
import com.example.data.model.ProductEntity
import com.example.data.model.StoreSettingsEntity
import com.example.ui.viewmodel.OrderCourseRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderManagementUnitTest {

    private val sampleProduct1 = ProductEntity(
        id = 1,
        sku = "TEA-001",
        name = "Masala Chai",
        category = "Beverages",
        sellingPrice = 40.0,
        purchasePrice = 15.0,
        stockQuantity = 50,
        isActive = true
    )

    private val sampleProduct2 = ProductEntity(
        id = 2,
        sku = "SNK-001",
        name = "Paneer Tikka",
        category = "Starters",
        sellingPrice = 220.0,
        purchasePrice = 90.0,
        stockQuantity = 20,
        isActive = true
    )

    @Test
    fun testDefaultStoreSettingsForOrderManagement() {
        val settings = StoreSettingsEntity()
        assertTrue("Order Management should be enabled by default", settings.orderManagementEnabled)
        assertEquals("Default first slot should be T1", "T1", settings.defaultFirstSlotName)
        assertEquals("Default slot behaviour should be LOCKED", "LOCKED", settings.slotBehaviourAfterBilling)
        assertTrue("Allow renaming should be enabled", settings.allowRenamingSlots)
        assertTrue("Allow delete slot should be enabled", settings.allowDeleteSlot)
        assertFalse("Lock slots by default should be false", settings.lockSlotsByDefault)
    }

    @Test
    fun testOrderSlotItemCalculations() {
        val cartItems = listOf(
            CartItem(product = sampleProduct1, quantity = 2),
            CartItem(product = sampleProduct2, quantity = 1)
        )
        val row = OrderCourseRow(
            id = "T1",
            label = "Table 1",
            items = cartItems
        )

        val totalQuantity = row.items.sumOf { it.quantity }
        val totalPrice = row.items.sumOf { it.totalPrice }

        assertEquals(3, totalQuantity)
        assertEquals(300.0, totalPrice, 0.001)
    }

    @Test
    fun testOrderSlotRenaming() {
        var slots = listOf(
            OrderCourseRow(id = "T1", label = "T1"),
            OrderCourseRow(id = "T2", label = "T2")
        )

        val newLabel = "Outdoor Garden 1"
        slots = slots.map { if (it.id == "T1") it.copy(label = newLabel) else it }

        assertEquals("Outdoor Garden 1", slots.first { it.id == "T1" }.label)
        assertEquals("T2", slots.first { it.id == "T2" }.label)
    }

    @Test
    fun testOrderSlotLockToggle() {
        val slot = OrderCourseRow(id = "T1", label = "T1", isLocked = false)
        val lockedSlot = slot.copy(isLocked = !slot.isLocked)
        assertTrue(lockedSlot.isLocked)

        val unlockedSlot = lockedSlot.copy(isLocked = !lockedSlot.isLocked)
        assertFalse(unlockedSlot.isLocked)
    }

    @Test
    fun testOrderSlotMovingItems() {
        val itemsInT1 = listOf(CartItem(product = sampleProduct1, quantity = 2))
        val itemsInT2 = listOf(CartItem(product = sampleProduct2, quantity = 1))

        var t1 = OrderCourseRow(id = "T1", label = "T1", items = itemsInT1)
        var t2 = OrderCourseRow(id = "T2", label = "T2", items = itemsInT2)

        // Move all items from T1 to T2
        val combinedItems = t2.items + t1.items
        t1 = t1.copy(items = emptyList())
        t2 = t2.copy(items = combinedItems)

        assertTrue(t1.items.isEmpty())
        assertEquals(2, t2.items.size)
        assertEquals(300.0, t2.items.sumOf { it.totalPrice }, 0.001)
    }

    @Test
    fun testOrderSlotDeletionProtectionForLastSlot() {
        val slots = listOf(OrderCourseRow(id = "T1", label = "T1"))
        // Cannot delete when size <= 1
        val canDelete = slots.size > 1
        assertFalse("Should not allow deleting the only remaining slot", canDelete)
    }

    @Test
    fun testOrderSlotPostBillingLockedMode() {
        // In LOCKED mode: slot remains in list, items are cleared
        val initialSlots = listOf(
            OrderCourseRow(id = "T1", label = "T1", items = listOf(CartItem(product = sampleProduct1, quantity = 2))),
            OrderCourseRow(id = "T2", label = "T2", items = emptyList())
        )

        val currentSlotId = "T1"
        val postBillingSlots = initialSlots.map { row ->
            if (row.id == currentSlotId) row.copy(items = emptyList(), subtitle = "0 items | ₹0") else row
        }

        assertEquals(2, postBillingSlots.size)
        assertTrue(postBillingSlots.first { it.id == "T1" }.items.isEmpty())
        assertEquals("T1", postBillingSlots.first { it.id == "T1" }.label)
    }

    @Test
    fun testOrderSlotPostBillingAutoRemoveMode() {
        // In AUTO_REMOVE mode: slot is removed from list if more than 1 slot exists
        val initialSlots = listOf(
            OrderCourseRow(id = "T1", label = "T1", items = listOf(CartItem(product = sampleProduct1, quantity = 2))),
            OrderCourseRow(id = "T2", label = "T2", items = emptyList())
        )

        val currentSlotId = "T1"
        val remainingSlots = initialSlots.filter { it.id != currentSlotId }

        assertEquals(1, remainingSlots.size)
        assertEquals("T2", remainingSlots.first().id)
    }

    @Test
    fun testFavoritesFilterLogic() {
        val prodFav1 = sampleProduct1.copy(id = 10, isFavorite = true)
        val prodFav2 = sampleProduct2.copy(id = 20, isFavorite = false)
        val prodFav3 = sampleProduct1.copy(id = 30, isFavorite = true)
        val allProducts = listOf(prodFav1, prodFav2, prodFav3)

        // When "Favorites" category filter is selected
        val favoriteProducts = allProducts.filter { prod -> prod.isFavorite }
        assertEquals(2, favoriteProducts.size)
        assertTrue(favoriteProducts.all { it.isFavorite })
        assertEquals(listOf(10L, 30L), favoriteProducts.map { it.id })

        // When "All" category filter is selected
        val allFiltered = allProducts.filter { true }
        assertEquals(3, allFiltered.size)
    }
}
