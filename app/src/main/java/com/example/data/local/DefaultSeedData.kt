package com.example.data.local

data class SeedCategory(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val defaultBudget: Double,
    val subcategories: List<String>
)

data class SeedPaymentMethod(
    val name: String,
    val iconKey: String
)

object DefaultSeedData {
    val categories = listOf(
        SeedCategory(
            name = "Household",
            iconKey = "home",
            colorHex = 0xFF0F2942,
            defaultBudget = 12000.0,
            subcategories = listOf("Grocery", "Milk", "Vegetables", "Fruits", "Food", "Household Items")
        ),
        SeedCategory(
            name = "Transportation",
            iconKey = "directions_car",
            colorHex = 0xFF0284C7,
            defaultBudget = 4000.0,
            subcategories = listOf("Petrol", "Diesel", "CNG", "Bus", "Train", "Taxi", "Vehicle Maintenance")
        ),
        SeedCategory(
            name = "Bills & Utilities",
            iconKey = "bolt",
            colorHex = 0xFFD97706,
            defaultBudget = 5000.0,
            subcategories = listOf("Electricity Bill", "Water Bill", "Mobile Recharge", "Phone Bill", "Internet / Wi-Fi", "Gas Bill")
        ),
        SeedCategory(
            name = "Personal",
            iconKey = "person",
            colorHex = 0xFF0E9F6E,
            defaultBudget = 5000.0,
            subcategories = listOf("Clothing", "Shopping", "Medical", "Education", "Entertainment", "Personal Care")
        ),
        SeedCategory(
            name = "Other Expenses",
            iconKey = "category",
            colorHex = 0xFF7C3AED,
            defaultBudget = 10000.0,
            subcategories = listOf("Rent", "EMI", "Insurance", "Travel", "Gifts", "Other Expenses")
        ),
    )

    val paymentMethods = listOf(
        SeedPaymentMethod("Cash", "payments"),
        SeedPaymentMethod("UPI", "qr_code_2"),
        SeedPaymentMethod("Debit Card", "credit_card"),
        SeedPaymentMethod("Credit Card", "credit_score"),
        SeedPaymentMethod("Bank Transfer", "account_balance"),
        SeedPaymentMethod("Other", "wallet"),
    )
}
