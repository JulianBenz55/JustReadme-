package com.aryan.reader.shared.ui

import androidx.compose.runtime.Composable
import com.aryan.reader.shared.EInkMode
import com.aryan.reader.shared.ReaderMotionPolicy

/**
 * Reads the current platform accessibility/animation setting for the reader.
 * The E-Ink mode always forces reduced motion: transitions only smear on E-Ink panels.
 */
@Composable
fun rememberReaderMotionPolicy(): ReaderMotionPolicy {
    val platformPolicy = rememberPlatformReaderMotionPolicy()
    return if (EInkMode.enabled) platformPolicy.copy(reduceMotion = true) else platformPolicy
}

@Composable
internal expect fun rememberPlatformReaderMotionPolicy(): ReaderMotionPolicy
