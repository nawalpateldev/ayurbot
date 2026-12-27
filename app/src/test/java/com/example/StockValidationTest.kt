package com.example

import com.example.data.model.LOW_STOCK_THRESHOLD
import com.example.data.model.MAX_CART_QTY_PER_ITEM
import com.example.data.model.Medicine
import com.example.data.model.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StockValidationTest {

    private fun med(stock: Long) = Medicine(
        id = "m1",
        name = "Test Churna",
        stockQty = stock
    )

    @Test
    fun `out of stock checks zero and negative stock`() {
        assertTrue(med(0).isOutOfStock())
        assertTrue(med(-3).isOutOfStock())
        assertFalse(med(1).isOutOfStock())
    }

    @Test
    fun `low stock applies strictly from 1 to LOW_STOCK_THRESHOLD`() {
        assertFalse(med(0).isLowStock())
        assertTrue(med(1).isLowStock())
        assertTrue(med(LOW_STOCK_THRESHOLD).isLowStock())
        assertFalse(med(LOW_STOCK_THRESHOLD + 1).isLowStock())
    }

    @Test
    fun `maxOrderableQty clamps safely between 0 and MAX_CART_QTY_PER_ITEM`() {
        assertEquals(0, med(-5).maxOrderableQty())
        assertEquals(0, med(0).maxOrderableQty())
        assertEquals(4, med(4).maxOrderableQty())
        assertEquals(MAX_CART_QTY_PER_ITEM, med(120).maxOrderableQty())
    }

    @Test
    fun `only DELIVERED orders can be reviewed`() {
        OrderStatus.entries.forEach { status ->
            if (status == OrderStatus.DELIVERED) {
                assertTrue("DELIVERED should allow review", status.canBeReviewed())
            } else {
                assertFalse("${status.name} must not allow review", status.canBeReviewed())
            }
        }
    }
}
