package com.mindspark.compose.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.R
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@Composable
fun MindSparkWordmark(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.mindspark_mascot),
            contentDescription = "MindSpark",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(if (compact) 30.dp else 38.dp)
                .clip(RoundedCornerShape(9.dp))
        )
        Text(
            text = "MindSpark",
            color = MsColors.Text,
            fontFamily = MsFonts.Display,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (compact) 18.sp else 22.sp
        )
    }
}
