package com.invatech.pockit.ui.common.mascot

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * [Momo] that springs in the first time it appears (drop, squash, settle). With [shiver] (worried
 * moments like over budget) it gives a short nervous side-to-side shake after landing. Thin wrapper
 * over [MascotPopIn], which also does Suzu.
 */
@Composable
fun MomoPopIn(
    modifier: Modifier = Modifier,
    mood: MomoMood = MomoMood.HAPPY,
    shiver: Boolean = false,
    interactive: Boolean = true,
    contentDescription: String = "Momo, your Pockit buddy"
) = MascotPopIn(MascotCharacter.MOMO, MascotMood.of(mood), modifier, shiver, interactive, contentDescription = contentDescription)
