package com.example.data.repository

import com.example.data.model.ProductEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StoreSettingsEntity
import java.util.Calendar

object SampleData {
    val initialSettings = StoreSettingsEntity(
        storeName = "Raja Cafe",
        storeAddress = "Plot 12, Food Boulevard, Gourmet Street",
        storePhone = "+91 8925624885",
        storeEmail = "dine@rajacafe.com",
        taxId = "GSTIN: 27AABCU9603R1ZM",
        currencySymbol = "₹",
        defaultTaxRate = 5.0,
        receiptHeader = "Thank you for dining with Raja Cafe!",
        receiptFooter = "Please visit again! Service charge optional.",
        enableSoundHaptics = true,
        cashierName = "Admin",
        trackProductStock = true,
        enableRawMaterial = true,
        lowStockThreshold = 5,
        lowStockAlertEnabled = true
    )

    val initialStaffMembers = listOf(
        com.example.data.model.StaffMember(staffId = "staff_admin", displayName = "Admin / Owner", role = "Manager"),
        com.example.data.model.StaffMember(staffId = "staff_alex", displayName = "Alex Rivera", role = "Cashier Terminal"),
        com.example.data.model.StaffMember(staffId = "staff_priya", displayName = "Priya Sharma", role = "Head Chef"),
        com.example.data.model.StaffMember(staffId = "staff_rahul", displayName = "Rahul Kapoor", role = "Floor Captain"),
        com.example.data.model.StaffMember(staffId = "staff_ravi", displayName = "Ravi", role = "Cashier")
    )

    val initialProducts = listOf(
        // Veg Starters (Exact items from Reference Screenshot)
        ProductEntity(
            sku = "VEG-001",
            barcode = "890123451001",
            name = "Green Salad",
            category = "Veg Starters",
            sellingPrice = 70.0,
            purchasePrice = 30.0,
            taxPercentage = 5.0,
            stockQuantity = 28,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = true,
            colorHex = "#16A34A",
            iconName = "salad",
            brand = "Raja Special",
            expiryDate = "25/09/26",
            description = "Crispy fresh farm green salad tossed with lemon herb dressing"
        ),
        ProductEntity(
            sku = "VEG-002",
            barcode = "890123451002",
            name = "Mini Salad",
            category = "Veg Starters",
            sellingPrice = 80.0,
            purchasePrice = 35.0,
            taxPercentage = 5.0,
            stockQuantity = 12,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#22C55E",
            iconName = "salad",
            brand = "Raja Special",
            expiryDate = "28/09/26",
            description = "Compact healthy crunch salad bowl"
        ),
        ProductEntity(
            sku = "FRU-001",
            barcode = "890123451003",
            name = "Fruit Bowl",
            category = "Veg Starters",
            sellingPrice = 60.0,
            purchasePrice = 25.0,
            taxPercentage = 5.0,
            stockQuantity = 3,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#F59E0B",
            iconName = "fruit",
            brand = "Raja Special",
            expiryDate = "20/09/26",
            description = "Seasonal fresh fruit medley with honey dressing"
        ),
        ProductEntity(
            sku = "VEG-003",
            barcode = "890123451004",
            name = "Cucumber & Carrot Salad",
            category = "Veg Starters",
            sellingPrice = 70.0,
            purchasePrice = 28.0,
            taxPercentage = 5.0,
            stockQuantity = 8,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#10B981",
            iconName = "salad",
            brand = "Raja Special",
            expiryDate = "22/09/26",
            description = "Finely sliced cucumber and carrot strips with chaat seasoning"
        ),
        ProductEntity(
            sku = "VEG-004",
            barcode = "890123451005",
            name = "Raja Special",
            category = "Veg Starters",
            sellingPrice = 70.0,
            purchasePrice = 30.0,
            taxPercentage = 5.0,
            stockQuantity = 45,
            minimumStock = 10,
            unit = "pcs",
            isActive = true,
            isFavorite = true,
            colorHex = "#3B82F6",
            iconName = "special",
            brand = "Raja Special",
            expiryDate = "28/09/26",
            description = "Chef special appetizer prepared with secret spice blend"
        ),
        ProductEntity(
            sku = "VEG-005",
            barcode = "890123451006",
            name = "Masala Papad",
            category = "Veg Starters",
            sellingPrice = 70.0,
            purchasePrice = 22.0,
            taxPercentage = 5.0,
            stockQuantity = 2,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#EA580C",
            iconName = "papad",
            brand = "Raja Special",
            expiryDate = "18/09/26",
            description = "Crispy roasted papad topped with spicy onion-tomato salsa"
        ),
        ProductEntity(
            sku = "VEG-006",
            barcode = "890123451007",
            name = "Onion Pakoda",
            category = "Veg Starters",
            sellingPrice = 80.0,
            purchasePrice = 32.0,
            taxPercentage = 5.0,
            stockQuantity = 32,
            minimumStock = 8,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#D97706",
            iconName = "pakoda",
            brand = "Raja Special",
            expiryDate = "26/09/26",
            description = "Deep fried spiced onion fritters with mint chutney"
        ),
        ProductEntity(
            sku = "VEG-007",
            barcode = "890123451008",
            name = "Capsicum Pakoda",
            category = "Veg Starters",
            sellingPrice = 80.0,
            purchasePrice = 32.0,
            taxPercentage = 5.0,
            stockQuantity = 10,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#15803D",
            iconName = "pakoda",
            brand = "Raja Special",
            expiryDate = "24/09/26",
            description = "Crispy bell pepper fritters coated in spiced gram flour"
        ),
        ProductEntity(
            sku = "VEG-008",
            barcode = "890123451009",
            name = "Gobi Manchurian",
            category = "Veg Starters",
            sellingPrice = 100.0,
            purchasePrice = 45.0,
            taxPercentage = 5.0,
            stockQuantity = 25,
            minimumStock = 6,
            unit = "pcs",
            isActive = true,
            isFavorite = true,
            colorHex = "#DC2626",
            iconName = "manchurian",
            brand = "Raja Special",
            expiryDate = "29/09/26",
            description = "Crispy cauliflower florets tossed in tangy spicy Indo-Chinese sauce"
        ),

        // Starters (from reference image)
        ProductEntity(
            sku = "STR-01",
            barcode = "890123450101",
            name = "Veg Soup",
            category = "Starters",
            sellingPrice = 120.0,
            purchasePrice = 45.0,
            taxPercentage = 5.0,
            stockQuantity = 24,
            minimumStock = 6,
            unit = "bowl",
            isActive = true,
            isFavorite = true,
            colorHex = "#F59E0B",
            iconName = "soup",
            brand = "House Special",
            hsnCode = "2104",
            expiryDate = "28/08/2026",
            batchNo = "BATCH-STR01",
            useRawMaterials = true,
            rawMaterialsJson = "RM-04||Ginger||15||g||ginger||#D97706;;RM-05||Cardamom||5||g||cardamom||#16A34A",
            description = "Warm comforting herb broth with garden fresh vegetables"
        ),
        ProductEntity(
            sku = "STR-02",
            barcode = "890123450102",
            name = "Garlic Bread",
            category = "Starters",
            sellingPrice = 140.0,
            purchasePrice = 50.0,
            taxPercentage = 5.0,
            stockQuantity = 18,
            minimumStock = 5,
            unit = "portion",
            isActive = true,
            isFavorite = false,
            colorHex = "#D97706",
            iconName = "bread",
            brand = "House Special",
            hsnCode = "1905",
            expiryDate = "29/08/2026",
            batchNo = "BATCH-STR02",
            useRawMaterials = true,
            rawMaterialsJson = "RM-07||Cinnamon||2||g||cinnamon||#B45309;;RM-02||Sugar||5||g||sugar||#E2E8F0",
            description = "Crispy toasted artisan baguette with rich garlic herb butter"
        ),
        ProductEntity(
            sku = "STR-03",
            barcode = "890123450103",
            name = "Paneer Tikka",
            category = "Starters",
            sellingPrice = 220.0,
            purchasePrice = 90.0,
            taxPercentage = 5.0,
            stockQuantity = 12,
            minimumStock = 4,
            unit = "plate",
            isActive = true,
            isFavorite = true,
            colorHex = "#EA580C",
            iconName = "tikka",
            brand = "House Special",
            hsnCode = "2106",
            expiryDate = "28/08/2026",
            batchNo = "BATCH-STR03",
            description = "Char-grilled spiced cottage cheese cubes with mint dip"
        ),
        ProductEntity(
            sku = "STR-04",
            barcode = "890123450104",
            name = "Crispy Corn",
            category = "Starters",
            sellingPrice = 160.0,
            purchasePrice = 60.0,
            taxPercentage = 5.0,
            stockQuantity = 20,
            minimumStock = 5,
            unit = "plate",
            isActive = true,
            isFavorite = false,
            colorHex = "#EAB308",
            iconName = "corn",
            brand = "House Special",
            hsnCode = "2005",
            expiryDate = "29/08/2026",
            batchNo = "BATCH-STR04",
            description = "Golden sweet corn kernels tossed with spices & herbs"
        ),

        // Main Course (from reference image)
        ProductEntity(
            sku = "MNC-01",
            barcode = "890123450201",
            name = "Chicken Burger",
            category = "Main Course",
            sellingPrice = 180.0,
            purchasePrice = 75.0,
            taxPercentage = 5.0,
            stockQuantity = 15,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = true,
            colorHex = "#E11D48",
            iconName = "burger",
            brand = "House Special",
            hsnCode = "2106",
            expiryDate = "29/08/2026",
            batchNo = "BATCH-MNC01",
            description = "Juicy grilled chicken patty with cheddar cheese and fresh lettuce"
        ),
        ProductEntity(
            sku = "MNC-02",
            barcode = "890123450202",
            name = "Grilled Chicken",
            category = "Main Course",
            sellingPrice = 320.0,
            purchasePrice = 140.0,
            taxPercentage = 5.0,
            stockQuantity = 10,
            minimumStock = 3,
            unit = "plate",
            isActive = true,
            isFavorite = false,
            colorHex = "#C2410C",
            iconName = "chicken",
            brand = "House Special",
            hsnCode = "0207",
            expiryDate = "28/08/2026",
            batchNo = "BATCH-MNC02",
            description = "Herb marinated tender chicken breast served with steamed veggies"
        ),
        ProductEntity(
            sku = "MNC-03",
            barcode = "890123450203",
            name = "Veg Pizza",
            category = "Main Course",
            sellingPrice = 280.0,
            purchasePrice = 110.0,
            taxPercentage = 5.0,
            stockQuantity = 8,
            minimumStock = 3,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#16A34A",
            iconName = "pizza",
            brand = "House Special",
            hsnCode = "1905",
            expiryDate = "29/08/2026",
            batchNo = "BATCH-MNC03",
            description = "Wood-fired thin crust pizza loaded with bell peppers, olives & mozzarella"
        ),
        ProductEntity(
            sku = "MNC-04",
            barcode = "890123450204",
            name = "Pasta Alfredo",
            category = "Main Course",
            sellingPrice = 250.0,
            purchasePrice = 95.0,
            taxPercentage = 5.0,
            stockQuantity = 14,
            minimumStock = 4,
            unit = "plate",
            isActive = true,
            isFavorite = true,
            colorHex = "#CA8A04",
            iconName = "pasta",
            brand = "House Special",
            hsnCode = "1902",
            expiryDate = "29/08/2026",
            batchNo = "BATCH-MNC04",
            description = "Creamy parmesan white sauce penne with garlic mushrooms"
        ),

        // Beverages (from reference image)
        ProductEntity(
            sku = "BEV-01",
            barcode = "890123450301",
            name = "Coke",
            category = "Beverages",
            sellingPrice = 60.0,
            purchasePrice = 25.0,
            taxPercentage = 5.0,
            stockQuantity = 50,
            minimumStock = 12,
            unit = "can",
            isActive = true,
            isFavorite = true,
            colorHex = "#DC2626",
            iconName = "soda",
            brand = "Coca Cola",
            hsnCode = "2202",
            expiryDate = "31/12/2026",
            batchNo = "BATCH-BEV01",
            description = "Chilled 330ml carbonated beverage"
        ),
        ProductEntity(
            sku = "BEV-02",
            barcode = "890123450302",
            name = "Lemonade",
            category = "Beverages",
            sellingPrice = 80.0,
            purchasePrice = 25.0,
            taxPercentage = 5.0,
            stockQuantity = 35,
            minimumStock = 10,
            unit = "glass",
            isActive = true,
            isFavorite = false,
            colorHex = "#84CC16",
            iconName = "lemonade",
            brand = "House Special",
            hsnCode = "2202",
            expiryDate = "30/09/2026",
            batchNo = "BATCH-BEV02",
            description = "Freshly squeezed lemon with mint leaves and crushed ice"
        ),
        ProductEntity(
            sku = "BEV-03",
            barcode = "890123450303",
            name = "Cold Coffee",
            category = "Beverages",
            sellingPrice = 110.0,
            purchasePrice = 40.0,
            taxPercentage = 5.0,
            stockQuantity = 30,
            minimumStock = 8,
            unit = "glass",
            isActive = true,
            isFavorite = true,
            colorHex = "#78350F",
            iconName = "coffee",
            brand = "House Special",
            hsnCode = "2202",
            expiryDate = "31/10/2026",
            batchNo = "BATCH-BEV03",
            useRawMaterials = true,
            rawMaterialsJson = "RM-06||Coffee Powder||20||g||coffee||#78350F;;RM-03||Milk||200||ml||milk||#3B82F6;;RM-02||Sugar||15||g||sugar||#E2E8F0",
            description = "Creamy blended espresso with vanilla ice cream"
        ),

        // Desserts (from reference image)
        ProductEntity(
            sku = "DES-01",
            barcode = "890123450401",
            name = "Brownie",
            category = "Desserts",
            sellingPrice = 150.0,
            purchasePrice = 55.0,
            taxPercentage = 5.0,
            stockQuantity = 16,
            minimumStock = 5,
            unit = "pcs",
            isActive = true,
            isFavorite = false,
            colorHex = "#451A03",
            iconName = "brownie",
            brand = "Bakery Fresh",
            hsnCode = "1905",
            expiryDate = "05/09/2026",
            batchNo = "BATCH-DES01",
            useRawMaterials = true,
            rawMaterialsJson = "RM-02||Sugar||50||g||sugar||#E2E8F0;;RM-03||Milk||50||ml||milk||#3B82F6",
            description = "Fudgy Belgian chocolate walnut brownie with warm ganache"
        ),
        ProductEntity(
            sku = "DES-02",
            barcode = "890123450402",
            name = "Ice Cream Sundae",
            category = "Desserts",
            sellingPrice = 160.0,
            purchasePrice = 60.0,
            taxPercentage = 5.0,
            stockQuantity = 20,
            minimumStock = 6,
            unit = "bowl",
            isActive = true,
            isFavorite = true,
            colorHex = "#EC4899",
            iconName = "icecream",
            brand = "House Special",
            hsnCode = "2105",
            expiryDate = "10/09/2026",
            batchNo = "BATCH-DES02",
            description = "Three scoops with nuts, hot fudge, and maraschino cherry"
        )
    )

    val initialRawMaterials = listOf(
        com.example.data.model.RawMaterialEntity(
            id = "RM-01",
            name = "Tea Powder",
            category = "Ingredients",
            currentStock = 5000.0,
            unit = "g",
            minStock = 500.0,
            unitCost = 120.0,
            batchNo = "RM001",
            iconType = "tea_powder",
            colorHex = "#92400E"
        ),
        com.example.data.model.RawMaterialEntity(
            id = "RM-02",
            name = "Sugar",
            category = "Ingredients",
            currentStock = 5000.0,
            unit = "g",
            minStock = 500.0,
            unitCost = 45.0,
            batchNo = "RM002",
            iconType = "sugar",
            colorHex = "#E2E8F0"
        ),
        com.example.data.model.RawMaterialEntity(
            id = "RM-03",
            name = "Milk",
            category = "Ingredients",
            currentStock = 20.0,
            unit = "L",
            minStock = 2.0,
            unitCost = 60.0,
            batchNo = "RM003",
            iconType = "milk",
            colorHex = "#3B82F6"
        ),
        com.example.data.model.RawMaterialEntity(
            id = "RM-04",
            name = "Ginger",
            category = "Ingredients",
            currentStock = 1000.0,
            unit = "g",
            minStock = 200.0,
            unitCost = 90.0,
            batchNo = "RM004",
            iconType = "ginger",
            colorHex = "#D97706"
        ),
        com.example.data.model.RawMaterialEntity(
            id = "RM-05",
            name = "Cardamom",
            category = "Ingredients",
            currentStock = 500.0,
            unit = "g",
            minStock = 100.0,
            unitCost = 400.0,
            batchNo = "RM005",
            iconType = "cardamom",
            colorHex = "#16A34A"
        ),
        com.example.data.model.RawMaterialEntity(
            id = "RM-06",
            name = "Coffee Powder",
            category = "Ingredients",
            currentStock = 3000.0,
            unit = "g",
            minStock = 500.0,
            unitCost = 350.0,
            batchNo = "RM006",
            iconType = "coffee",
            colorHex = "#78350F"
        ),
        com.example.data.model.RawMaterialEntity(
            id = "RM-07",
            name = "Cinnamon",
            category = "Ingredients",
            currentStock = 1000.0,
            unit = "g",
            minStock = 200.0,
            unitCost = 280.0,
            batchNo = "RM007",
            iconType = "cinnamon",
            colorHex = "#B45309"
        )
    )

    fun generateInitialSales(): List<Pair<SaleEntity, List<SaleItemEntity>>> {
        val now = System.currentTimeMillis()
        val calendar = Calendar.getInstance()
        val salesList = mutableListOf<Pair<SaleEntity, List<SaleItemEntity>>>()

        // Generate past 5 days of sales for realistic analytics
        val saleConfigs = listOf(
            Triple(0, "QR_UPI", listOf(Pair("Oat Caramel Latte", 2), Pair("Butter Croissant", 2))),
            Triple(0, "CASH", listOf(Pair("Espresso Roast", 1), Pair("Artisan Avocado Toast", 1))),
            Triple(0, "CARD", listOf(Pair("USB-C Fast Charger 65W", 1), Pair("Espresso Roast", 2))),
            Triple(1, "QR_UPI", listOf(Pair("Smoked Turkey Panini", 2), Pair("Matcha Green Tea", 2))),
            Triple(1, "CASH", listOf(Pair("Premium Cotton T-Shirt", 1), Pair("Canvas Tote Bag", 1))),
            Triple(2, "CARD", listOf(Pair("Oat Caramel Latte", 3), Pair("Blueberry Muffin", 3))),
            Triple(3, "QR_UPI", listOf(Pair("Wireless Bluetooth Mouse", 1), Pair("Espresso Roast", 1))),
            Triple(3, "CASH", listOf(Pair("Matcha Green Tea", 1), Pair("Artisan Avocado Toast", 1))),
            Triple(4, "CARD", listOf(Pair("Smoked Turkey Panini", 1), Pair("Oat Caramel Latte", 1))),
            Triple(4, "CASH", listOf(Pair("Canvas Tote Bag", 2)))
        )

        saleConfigs.forEachIndexed { index, (daysAgo, payMethod, itemsSpec) ->
            calendar.timeInMillis = now - (daysAgo * 86400000L) - (index * 3600000L)
            val saleTime = calendar.timeInMillis
            val receiptNum = "INV-2025-%04d".format(128 - index)

            val saleItems = itemsSpec.mapIndexed { itemIndex, (prodName, qty) ->
                val prod = initialProducts.find { it.name == prodName } ?: initialProducts.first()
                val unitP = prod.sellingPrice
                val unitC = prod.costPrice
                SaleItemEntity(
                    id = 0,
                    saleId = 0,
                    productId = (itemIndex + 1).toLong(),
                    productName = prod.name,
                    category = prod.category,
                    quantity = qty,
                    unitPrice = unitP,
                    unitCost = unitC,
                    totalPrice = unitP * qty
                )
            }

            val subtotal = saleItems.sumOf { it.totalPrice }
            val totalCost = saleItems.sumOf { it.unitCost * it.quantity }
            val taxRate = 5.0
            val taxAmount = subtotal * (taxRate / 100.0)
            val discountAmount = if (index % 3 == 0) 50.0 else 0.0
            val totalAmount = subtotal + taxAmount - discountAmount
            val tendered = if (payMethod == "CASH") Math.ceil(totalAmount / 100.0) * 100.0 else totalAmount
            val change = if (payMethod == "CASH") tendered - totalAmount else 0.0

            val customerNames = listOf("Walk-in Customer", "Priya Patel", "Amit Verma", "Rahul Sharma", "Sneha Gupta")
            val sampleCashiers = initialStaffMembers.map { it.displayName }
            val sampleOrderTypes = listOf("Dine-In", "Takeaway", "Delivery", "Sale", "Dine-In", "Takeaway", "Delivery", "Sale", "Takeaway", "")
            val sampleAttendees = listOf("Ravi", "Alex Rivera", "Priya", "Suresh", "Anita")
            val sampleTables = listOf("T1", "T2", "T3", "T4", "Table 5")

            val sale = SaleEntity(
                id = 0,
                receiptNumber = receiptNum,
                timestamp = saleTime,
                subtotal = subtotal,
                taxRate = taxRate,
                taxAmount = taxAmount,
                discountAmount = discountAmount,
                totalAmount = totalAmount,
                totalCost = totalCost,
                paymentMethod = payMethod,
                amountTendered = tendered,
                changeGiven = change,
                status = "COMPLETED",
                customerName = customerNames[index % customerNames.size],
                cashierName = sampleCashiers[index % sampleCashiers.size],
                orderType = sampleOrderTypes[index % sampleOrderTypes.size],
                attendeeName = sampleAttendees[index % sampleAttendees.size],
                tableName = sampleTables[index % sampleTables.size]
            )

            salesList.add(Pair(sale, saleItems))
        }

        return salesList
    }
}
