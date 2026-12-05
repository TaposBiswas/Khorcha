package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CategoryKind {
    EXPENSE,
    INCOME
}

@Entity(tableName = "categories")
data class CategoryItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val kind: CategoryKind,
    val name: String,
    val subcategoriesRaw: String = "", // Comma-separated or newline-separated
    val iconKey: String = "category",
    val colorHex: String = "#10B981",
    val isCustom: Boolean = false,
    val orderIndex: Int = 0
) {
    fun getSubcategories(): List<String> {
        if (subcategoriesRaw.isBlank()) return emptyList()
        return subcategoriesRaw.split(";;").map { it.trim() }.filter { it.isNotEmpty() }
    }

    companion object {
        fun encodeSubcategories(list: List<String>): String {
            return list.joinToString(";;")
        }

        fun getDefaultExpenseCategories(): List<CategoryItem> = listOf(
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Food and Groceries",
                subcategoriesRaw = listOf(
                    "Vegetables",
                    "Fish and Meat",
                    "Rice and Other Staples",
                    "Eggs and Dairy",
                    "Fruits",
                    "Cooking Ingredients and Spices",
                    "Snacks",
                    "Sweets and Desserts",
                    "Fast Food",
                    "Restaurant and Eating Out",
                    "Tea, Coffee and Drinks",
                    "Other Food"
                ).joinToString(";;"),
                iconKey = "food",
                colorHex = "#F59E0B",
                orderIndex = 1
            ),
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Housing and Utilities",
                subcategoriesRaw = listOf(
                    "Room Rent",
                    "Electricity",
                    "Water",
                    "Internet",
                    "Household Supplies",
                    "Repairs and Maintenance",
                    "Other Household Expenses"
                ).joinToString(";;"),
                iconKey = "home",
                colorHex = "#3B82F6",
                orderIndex = 2
            ),
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Transportation and Travel",
                subcategoriesRaw = listOf(
                    "Local Transport",
                    "Bus and Train",
                    "Dhaka Travel — Going",
                    "Dhaka Travel — Returning",
                    "Home Travel — Going",
                    "Home Travel — Returning",
                    "Rickshaw and CNG",
                    "Other Travel"
                ).joinToString(";;"),
                iconKey = "commute",
                colorHex = "#8B5CF6",
                orderIndex = 3
            ),
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Personal and Shopping",
                subcategoriesRaw = listOf(
                    "Perfume",
                    "Clothing",
                    "Shoes and Accessories",
                    "Gifts",
                    "Random Purchases",
                    "Personal Care",
                    "Other Shopping"
                ).joinToString(";;"),
                iconKey = "shopping",
                colorHex = "#EC4899",
                orderIndex = 4
            ),
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Communication",
                subcategoriesRaw = listOf(
                    "Mobile Recharge",
                    "Internet Packages",
                    "Phone Accessories"
                ).joinToString(";;"),
                iconKey = "phone",
                colorHex = "#06B6D4",
                orderIndex = 5
            ),
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Money and Financial",
                subcategoriesRaw = listOf(
                    "Sending Money to Someone",
                    "Bank Charges",
                    "Mobile Financial Service Charges",
                    "Other Financial Expenses"
                ).joinToString(";;"),
                iconKey = "money",
                colorHex = "#EF4444",
                orderIndex = 6
            ),
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Education and Work",
                subcategoriesRaw = listOf(
                    "Books and Stationery",
                    "Study Materials",
                    "Work-Related Expenses",
                    "Other Education Expenses"
                ).joinToString(";;"),
                iconKey = "school",
                colorHex = "#10B981",
                orderIndex = 7
            ),
            CategoryItem(
                kind = CategoryKind.EXPENSE,
                name = "Other",
                subcategoriesRaw = listOf(
                    "Medical Expenses",
                    "Entertainment",
                    "Family Expenses",
                    "Donations",
                    "Miscellaneous"
                ).joinToString(";;"),
                iconKey = "more",
                colorHex = "#6B7280",
                orderIndex = 8
            )
        )

        fun getDefaultIncomeCategories(): List<CategoryItem> = listOf(
            CategoryItem(kind = CategoryKind.INCOME, name = "Salary", iconKey = "work", colorHex = "#10B981", orderIndex = 1),
            CategoryItem(kind = CategoryKind.INCOME, name = "Tuition Income", iconKey = "school", colorHex = "#059669", orderIndex = 2),
            CategoryItem(kind = CategoryKind.INCOME, name = "Lunch Bill / Allowance", iconKey = "food", colorHex = "#34D399", orderIndex = 3),
            CategoryItem(kind = CategoryKind.INCOME, name = "Money from Home", iconKey = "home", colorHex = "#3B82F6", orderIndex = 4),
            CategoryItem(kind = CategoryKind.INCOME, name = "Gift Received", iconKey = "gift", colorHex = "#EC4899", orderIndex = 5),
            CategoryItem(kind = CategoryKind.INCOME, name = "Freelance Income", iconKey = "laptop", colorHex = "#8B5CF6", orderIndex = 6),
            CategoryItem(kind = CategoryKind.INCOME, name = "Refund", iconKey = "refresh", colorHex = "#F59E0B", orderIndex = 7),
            CategoryItem(kind = CategoryKind.INCOME, name = "Interest Received", iconKey = "trending_up", colorHex = "#06B6D4", orderIndex = 8),
            CategoryItem(kind = CategoryKind.INCOME, name = "Other Income", iconKey = "more", colorHex = "#6B7280", orderIndex = 9)
        )
    }
}
