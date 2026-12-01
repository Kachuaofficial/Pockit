package com.invatech.pockit.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.theme.*

@Composable
fun PockitBottomBar(currentRoute: String?, onNavigate: (Screen) -> Unit, modifier: Modifier = Modifier) {
    val motion by MotionSettings.enabled.collectAsState()
    val festival = LocalFestivalTheme.current
    Box(modifier.navigationBarsPadding().padding(horizontal=16.dp,vertical=8.dp).fillMaxWidth()) {
      Surface(Modifier.fillMaxWidth(),
        color=festival.palette.surface,
        contentColor=festival.palette.text,
        shape=RoundedCornerShape(32.dp),
        border=BorderStroke(1.dp,festival.palette.border),
        shadowElevation = 3.dp) {
        Row(Modifier.selectableGroup().padding(5.dp)) {
            bottomBarScreens.forEach { screen ->
                val selected=currentRoute==screen.route
                val tint by animateColorAsState(
                    if(selected) {
                        if (festival.isChristmas) festival.palette.secondary else Color(0xFFE64F7B)
                    } else festival.palette.textMuted,
                    tween(if(motion) 200 else 0),label="navigation_tint")
                Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp))
                    .background(if(selected) Brush.radialGradient(
                        if (festival.isChristmas) {
                            listOf(festival.palette.secondarySoft, festival.palette.elevated)
                        } else {
                            listOf(Color(0xFFFFDDE7), Color(0xFFFFEEF3))
                        },
                        center=Offset(70f,70f),radius=150f)
                        else Brush.linearGradient(listOf(Color.Transparent,Color.Transparent)))
                    .selectable(selected,role=Role.Tab,onClick={if(!selected) onNavigate(screen)})
                    .padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Icon(screen.icon,screen.label,Modifier.size(24.dp),tint=tint)
                    Text(screen.label,fontSize=10.sp,lineHeight=14.sp,fontWeight=if(selected) FontWeight.SemiBold else FontWeight.Normal,
                        color=tint,maxLines=2,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
      }
      ChristmasNavigationDecor()
    }
}
