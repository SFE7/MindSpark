package com.mindspark.compose.ui.shell

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.mindspark.compose.R
import com.mindspark.compose.ui.Routes
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

private data class BottomNavItem(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

private val bottomNavItems = listOf(
    BottomNavItem(Routes.HOME, R.string.nav_rooms, Icons.Outlined.GridView),
    BottomNavItem(Routes.SESSIONS, R.string.nav_sessions, Icons.Outlined.History),
    BottomNavItem(Routes.BILLING, R.string.nav_plans, Icons.Outlined.CreditCard)
)

@Composable
fun BottomNavBar(
    currentRoute: String?,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MsColors.Surface,
        contentColor = MsColors.Text
    ) {
        bottomNavItems.forEach { item ->
            val selected = currentRoute == item.route
            val label = stringResource(item.labelRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectRoute(item.route) },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = label
                    )
                },
                label = {
                    Text(
                        text = label,
                        fontFamily = MsFonts.Body
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MsColors.Primary,
                    selectedTextColor = MsColors.Primary,
                    indicatorColor = MsColors.Primary.copy(alpha = 0.16f),
                    unselectedIconColor = MsColors.TextMuted,
                    unselectedTextColor = MsColors.TextMuted
                )
            )
        }
    }
}
