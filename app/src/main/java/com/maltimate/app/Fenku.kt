package com.maltimate.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Fenku the Kelb tal-Fenek (Pharaoh Hound, Malta's national dog) —
// MaltiMate's mascot companion. Mina is the tutor who talks; Fenku
// cheers the learner on, Duolingo-style.

@Composable
fun FenkuImage(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    celebrate: Boolean = false,
    bounce: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "fenkuBounce")
    val offsetY by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (bounce) -6f else 0f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "fenkuOffset"
    )
    Image(
        painter = painterResource(if (celebrate) R.drawable.fenku_celebrate else R.drawable.fenku),
        contentDescription = "Fenku the Kelb tal-Fenek, MaltiMate mascot",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .offset(y = offsetY.dp)
    )
}

@Composable
fun FenkuSpeech(
    text: String,
    modifier: Modifier = Modifier,
    fenkuSize: Dp = 84.dp,
    celebrate: Boolean = false
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        FenkuImage(size = fenkuSize, celebrate = celebrate)
        Spacer(Modifier.width(10.dp))
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 2.dp,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

fun fenkuHomeLine(streak: Int, done: Int): String = when {
    done == 0 -> "Bonġu! Jien Fenku 🐾 Lest biex titgħallem? (Ready to learn?)"
    streak >= 7 -> "Prosit! 🔥 $streak ġranet streak! (Amazing streak — keep going!)"
    streak >= 2 -> "Ejja! 🔥 Streak ta' $streak ġranet. (Let's keep it alive today!)"
    streak == 1 -> "Tajjeb ħafna! Lezzjoni oħra llum? (One more lesson today?)"
    else -> "Bonġu! Lest biex titgħallem? (Ready to learn some Maltese?)"
}
