package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryIcons {
    val availableKeys = listOf(
        "restaurant", "shopping_basket", "receipt_long", "shopping_bag",
        "directions_car", "local_hospital", "swap_horiz", "autorenew",
        "trending_up", "local_cafe", "flight", "home",
        "school", "movie", "sports_esports", "local_gas_station",
        "pets", "account_balance_wallet", "category"
    )

    val presetColors = listOf(
        0xFFF97316, 0xFF22C55E, 0xFF3B82F6, 0xFFEC4899,
        0xFF06B6D4, 0xFFEF4444, 0xFF8B5CF6, 0xFFF59E0B,
        0xFF10B981, 0xFF14B8A6, 0xFF6366F1, 0xFF64748B
    )

    fun resolve(key: String): ImageVector {
        return when (key) {
            "restaurant" -> Icons.Rounded.Restaurant
            "shopping_basket" -> Icons.Rounded.ShoppingBasket
            "receipt_long" -> Icons.Rounded.ReceiptLong
            "shopping_bag" -> Icons.Rounded.ShoppingBag
            "directions_car" -> Icons.Rounded.DirectionsCar
            "local_hospital" -> Icons.Rounded.LocalHospital
            "swap_horiz" -> Icons.Rounded.SwapHoriz
            "autorenew" -> Icons.Rounded.Autorenew
            "trending_up" -> Icons.Rounded.TrendingUp
            "local_cafe" -> Icons.Rounded.LocalCafe
            "flight" -> Icons.Rounded.Flight
            "home" -> Icons.Rounded.Home
            "school" -> Icons.Rounded.School
            "movie" -> Icons.Rounded.Movie
            "sports_esports" -> Icons.Rounded.SportsEsports
            "local_gas_station" -> Icons.Rounded.LocalGasStation
            "pets" -> Icons.Rounded.Pets
            "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
            else -> Icons.Rounded.Category
        }
    }
}
