package com.example

import com.example.data.model.ProductEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductCatalogUnitTest {

    @Test
    fun `product entity calculates margins, profit and stock states accurately`() {
        val product = ProductEntity(
            id = 1L,
            sku = "COF-001",
            barcode = "789123450001",
            name = "Espresso Roast",
            category = "Beverages",
            sellingPrice = 4.00,
            purchasePrice = 1.00,
            taxPercentage = 8.0,
            stockQuantity = 4,
            minimumStock = 10,
            unit = "pcs",
            isActive = true
        )

        assertEquals(3.00, product.profitPerUnit, 0.001)
        assertEquals(75.0, product.profitMarginPercent, 0.001)
        assertEquals(300.0, product.markupPercent, 0.001)
        assertTrue(product.isLowStock)
        assertFalse(product.isOutOfStock)
        assertTrue(product.isActive)
        assertEquals("pcs", product.unit)
    }

    @Test
    fun `out of stock detection when quantity is zero`() {
        val product = ProductEntity(
            sku = "SNC-003",
            barcode = "789123450012",
            name = "Dark Chocolate",
            category = "Snacks",
            sellingPrice = 4.50,
            purchasePrice = 1.75,
            stockQuantity = 0,
            minimumStock = 5,
            unit = "bar",
            isActive = false
        )

        assertTrue(product.isOutOfStock)
        assertFalse(product.isLowStock)
        assertFalse(product.isActive)
    }

    @Test
    fun `inventory summary row counts active, low stock, and out of stock accurately`() {
        val products = listOf(
            ProductEntity(id = 1, sku = "SKU-1", name = "Item 1", category = "Cat", sellingPrice = 10.0, stockQuantity = 15, minimumStock = 5, isActive = true),
            ProductEntity(id = 2, sku = "SKU-2", name = "Item 2", category = "Cat", sellingPrice = 10.0, stockQuantity = 3, minimumStock = 10, isActive = true),
            ProductEntity(id = 3, sku = "SKU-3", name = "Item 3", category = "Cat", sellingPrice = 10.0, stockQuantity = 0, minimumStock = 5, isActive = false),
            ProductEntity(id = 4, sku = "SKU-4", name = "Item 4", category = "Cat", sellingPrice = 10.0, stockQuantity = 20, minimumStock = 5, isActive = true)
        )

        val activeCount = products.count { it.isActive }
        val lowStockCount = products.count { it.isLowStock }
        val outOfStockCount = products.count { it.isOutOfStock }

        assertEquals(3, activeCount)
        assertEquals(1, lowStockCount)
        assertEquals(1, outOfStockCount)
    }

    @Test
    fun `expiry date prefix removal displays only the date without gap`() {
        val testCases = listOf(
            "Exp: 25/09/26" to "25/09/26",
            "EXP: 28/08/2026" to "28/08/2026",
            "Exp 10/10/26" to "10/10/26",
            "25/09/26" to "25/09/26"
        )

        for ((input, expected) in testCases) {
            val formatted = input.trim()
                .removePrefix("Exp:")
                .removePrefix("EXP:")
                .removePrefix("exp:")
                .removePrefix("Exp")
                .removePrefix("EXP")
                .removePrefix("exp")
                .trim()
            assertEquals(expected, formatted)
        }
    }
}
