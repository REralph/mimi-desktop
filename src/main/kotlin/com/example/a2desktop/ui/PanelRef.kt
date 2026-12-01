package com.example.a2desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Gives a piece of the Vitality card its Reference-mode number (the desktop's devRef); the phone's PanelRef.kt does the same with its ref. */
@Composable
internal fun Modifier.panelRef(id: String, name: String): Modifier = devRef(id, name)
