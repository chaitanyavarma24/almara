package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Style
import androidx.compose.ui.graphics.vector.ImageVector

enum class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    CLOSET("closet", "Closet", Icons.Filled.Checkroom, Icons.Outlined.Checkroom, "nav_closet"),
    OUTFITS("outfits", "Outfits", Icons.Filled.Style, Icons.Outlined.Style, "nav_outfits"),
    LAUNDRY("laundry", "Laundry", Icons.Filled.LocalLaundryService, Icons.Outlined.LocalLaundryService, "nav_laundry"),
    CALENDAR("calendar", "Calendar", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
}

object WardrobeRoutes {
    const val ADD_ITEM = "add_item"
    const val ITEM_DETAIL = "item_detail"
    const val AI_STYLIST = "ai_stylist"
    const val INSIGHTS = "insights"
    const val SETTINGS = "settings"
}
