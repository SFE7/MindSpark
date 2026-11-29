package com.mindspark.compose.features.votepool.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun PoolVoteStepper(
    myVotes: Int,
    canRemove: Boolean,
    canAdd: Boolean,
    onRemove: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(MsColors.SurfaceRaised)
            .border(1.dp, MsColors.BorderGlass, shape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onRemove, enabled = canRemove) {
            Text(
                text = "\u2212",
                fontFamily = MsFonts.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = if (canRemove) MsColors.Text else MsColors.TextSubtle
            )
        }
        Text(
            text = "\uD83D\uDDF3 $myVotes",
            fontFamily = MsFonts.Mono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = MsColors.Gold
        )
        IconButton(onClick = onAdd, enabled = canAdd) {
            Text(
                text = "+",
                fontFamily = MsFonts.Mono,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = if (canAdd) MsColors.PrimaryLight else MsColors.TextSubtle
            )
        }
    }
}
