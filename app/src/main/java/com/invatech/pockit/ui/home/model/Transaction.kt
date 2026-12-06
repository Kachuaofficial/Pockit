package com.invatech.pockit.ui.home.model

/*
 * Category labels, icons and tints used by transaction entry and receipt suggestions.
 * Saved wallet events are defined separately in WalletTransaction.kt.
 */

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Face
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.invatech.pockit.ui.theme.LocalPockitPalette
import androidx.compose.ui.graphics.vector.ImageVector

enum class Category(
    val label: String,
    val icon: ImageVector,
    private val tone: Tone
) {
    Food("Food", Icons.Outlined.Restaurant, Tone.Warm),
    Groceries("Groceries", Icons.Outlined.ShoppingBag, Tone.Fresh),
    Health("Health", Icons.Outlined.Spa, Tone.Fresh),
    Income("Income", Icons.Outlined.AccountBalanceWallet, Tone.Fresh),
    Greens("Greens", Icons.Outlined.Spa, Tone.Fresh),
    Dessert("Dessert", Icons.Outlined.Cake, Tone.Warm),
    Car("Car", Icons.Outlined.DirectionsCar, Tone.Cool),
    Game("Game", Icons.Outlined.SportsEsports, Tone.Brand),
    Cosmetic("Cosmetic", Icons.Outlined.Face, Tone.Brand),
    Sport("Sport", Icons.Outlined.SportsSoccer, Tone.Fresh),
    Shopping("Shopping", Icons.Outlined.ShoppingBag, Tone.Brand),
    Travel("Travel", Icons.Outlined.DirectionsCar, Tone.Cool),
    Entertainment("Entertainment", Icons.Outlined.Movie, Tone.Brand),
    Salary("Salary", Icons.Outlined.AccountBalanceWallet, Tone.Fresh),
    Bills("Bills", Icons.Outlined.ReceiptLong, Tone.Brand),
    Other("Other", Icons.Outlined.Category, Tone.Warm);

    /** Semantic tile tint; resolved from the active palette so it follows light/dark. */
    enum class Tone { Warm, Fresh, Cool, Brand }

    val tint: Color
        @Composable @ReadOnlyComposable get() = LocalPockitPalette.current.let {
            when (tone) { Tone.Warm -> it.tintWarm; Tone.Fresh -> it.tintFresh; Tone.Cool -> it.tintCool; Tone.Brand -> it.primarySoft }
        }
}
