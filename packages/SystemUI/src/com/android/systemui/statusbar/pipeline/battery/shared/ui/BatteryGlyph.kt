/*
 * Copyright (C) 2025 The Android Open Source Project
 * Copyright (C) 2026 FundamentalOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.pipeline.battery.shared.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addSvg
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.min

/**
 * *What*
 *
 * Here we define the glyphs that can show in the battery icon. Anything that can render inside of
 * the composed icon must be defined here, as an svg path with a [width] and [height]. The
 * dimensions of the glyphs should be relative to a 19.5x12 canvas.
 *
 * *Why*
 *
 * In short:
 * 1. text rendering is too heavyweight for what we need here.
 * 2. We don't want to rely on the existence of fonts for correctness
 *
 * We need _exactly_ the glyphs representing "0" -> "9", plus a small handful of attributions to
 * render inside of the battery asset itself. Doing this with text + other svg assets means that we
 * need to lean on the entire text rendering stack just to get 1-3 characters to show. This would
 * also end up taking into account things like ellipsizing, which we straight up do not need.
 *
 * Secondly, we want this to work at all display sizes _without depending on the source font for
 * correctness_. This icon should render correctly as if it were a collection of pre-baked svg
 * assets.
 *
 * *How can I change the font*
 *
 * In order to customize the look of these glyphs, you can do the following:
 * 1. Render your asset (0-9 digit, or other symbol) into a 19.5x12 canvas
 * 2. Make sure that this asset fits in all potential other contexts 2a. If you are updating a
 *    number, make sure it fits with all other numbers, and next to any attributions (charging
 *    symbol, power save symbol, etc.) 2b. If you are updating a symbol, make sure likewise that it
 *    fits next to all number pairings
 * 3. Trace the glyph into an SVG path. _Ensure that there is no extra whitespace around the SVG
 *    path!_
 * 4. Update or add the glyph here, copying the SVG path and updating the [width] and [height] to
 *    the appropriate value from the svg view box
 *
 * The digits here are those of Fundamental Numerals (HGHT 100, wght 700, ROND 100), 8.8 high, with
 * fewer curves than in the font.
 *
 * *What about localization?*
 *
 * Localization will be handled manually. Given that we are throwing away the text system, we will
 * have to discern every textual variant of the 0-9 glyphs and override their values here based on
 * the locale. This is still being worked on and the design is TBD.
 *
 * *Why are there "Large" variants?*
 *
 * To keep things simple, we just package up a given attribution potentially twice. If displaying by
 * itself, then we can use the "large" variant of the given glyph. Else, we consider it to be inline
 * amongst other glyphs and use the default version. The selection between which one to use happens
 * down in the view model layer.
 */

/** Top-level, common interface. Glyphs are all defined on a 19.5x12 canvas */
interface Glyph {
    /** The exact width of this glyph, on the 19.5x12 canvas */
    val width: Float
    /** The exact height of this glyph, on the 19.5x12 canvas */
    val height: Float

    /** A single path defines this glyph */
    val path: Path

    fun draw(drawScope: DrawScope, colors: BatteryColors) {
        drawScope.apply { drawPath(path, color = colors.glyph) }
    }
}

/** Text bad, glyph good */
sealed interface BatteryGlyph : Glyph {
    fun scaledSize(scale: Float) = Size(width = width * scale, height = height * scale)

    fun scaleTo(w: Float, h: Float): Float {
        // Similar to PathSpec.scaleTo
        val xScale = w / width
        val yScale = h / height

        return min(xScale, yScale)
    }

    data object Bolt : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M7.672,3.375L4.302,3.375L5.038,0.563C5.113,0.281 4.91,0 4.633,0C4.515,0 4.398,0.056 4.324,0.146L0.09,5.051C-0.102,5.276 0.047,5.625 0.335,5.625L3.705,5.625L2.969,8.438C2.895,8.719 3.097,9 3.374,9C3.492,9 3.609,8.944 3.684,8.854L7.917,3.949C8.109,3.724 7.96,3.375 7.672,3.375Z"
                )
            }

        override val width: Float = 8.00f
        override val height: Float = 9.00f
    }

    data object Plus : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M4.248,0C4.745,0 5.148,0.403 5.148,0.9V3.35H7.6C8.097,3.35 8.5,3.753 8.5,4.25C8.5,4.747 8.097,5.149 7.6,5.149H5.148V7.6C5.148,8.097 4.745,8.5 4.248,8.5C3.751,8.5 3.349,8.097 3.349,7.6V5.149H0.9C0.403,5.149 0,4.747 0,4.25C0,3.753 0.403,3.35 0.9,3.35H3.349V0.9C3.349,0.403 3.751,0 4.248,0Z"
                )
            }

        override val width: Float = 8.50f
        override val height: Float = 8.50f
    }

    data object Defend : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M-0.004,2.337C-0.004,2.09 0.145,1.865 0.373,1.787C1.048,1.551 2.487,0.989 3.642,0.124C3.745,0.045 3.87,0 3.996,0C4.122,0 4.247,0.045 4.35,0.124C5.504,0.989 6.944,1.551 7.619,1.787C7.859,1.865 8.007,2.09 7.996,2.337C7.801,7.461 4.236,9 3.996,9C3.756,9 0.191,7.461 -0.004,2.337ZM3.996,7.449C4.259,7.285 4.605,7.024 4.956,6.643C5.616,5.927 6.335,4.749 6.526,2.885C5.841,2.614 4.892,2.187 3.996,1.602L3.996,7.449Z"
                )
            }

        override val width: Float = 8.00f
        override val height: Float = 9.00f
    }

    data object Question : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M2.85,6.438C2.591,6.438 2.363,6.356 2.167,6.193C1.975,6.025 1.879,5.823 1.879,5.588V5.557C1.879,5.209 1.958,4.911 2.117,4.663C2.276,4.416 2.545,4.143 2.925,3.845C3.276,3.572 3.537,3.346 3.708,3.166C3.883,2.985 3.971,2.792 3.971,2.587C3.971,2.31 3.869,2.091 3.664,1.932C3.464,1.768 3.188,1.687 2.837,1.687C2.616,1.687 2.418,1.722 2.242,1.794C2.067,1.865 1.919,1.961 1.798,2.083C1.677,2.205 1.568,2.322 1.472,2.435C1.38,2.545 1.242,2.62 1.059,2.662C0.879,2.7 0.687,2.67 0.482,2.574C0.282,2.477 0.14,2.32 0.057,2.102C-0.023,1.884 -0.019,1.668 0.069,1.454C0.161,1.24 0.34,1.015 0.608,0.78C0.879,0.541 1.207,0.352 1.591,0.214C1.975,0.071 2.426,0 2.944,0C3.866,0 4.605,0.231 5.161,0.692C5.72,1.15 6,1.739 6,2.461C6,2.897 5.889,3.287 5.668,3.631C5.451,3.971 5.098,4.315 4.61,4.663C4.326,4.869 4.127,5.049 4.015,5.205C3.902,5.36 3.835,5.546 3.814,5.765V5.777C3.781,5.945 3.679,6.098 3.507,6.237C3.336,6.371 3.117,6.438 2.85,6.438ZM2.837,10C2.495,10 2.205,9.885 1.967,9.654C1.733,9.423 1.616,9.14 1.616,8.804C1.616,8.477 1.733,8.2 1.967,7.974C2.205,7.747 2.495,7.634 2.837,7.634C3.18,7.634 3.47,7.747 3.708,7.974C3.95,8.2 4.071,8.477 4.071,8.804C4.071,9.14 3.952,9.423 3.714,9.654C3.476,9.885 3.184,10 2.837,10Z"
                )
            }

        override val width: Float = 6.00f
        override val height: Float = 10.00f
    }

    data object Zero : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M3.48,0C6.04,0.01 6.92,2.25 6.94,4.46C6.96,6.6 6.13,9.06 3.58,9.07C2.71,9.07 1.86,8.83 1.23,8.21C0.23,7.25 -0.01,5.76 0,4.44C0.02,2.22 0.92,-0.01 3.48,0ZM3.49,1.48C1.32,1.44 1.4,5.87 2.37,7.07C2.64,7.41 3.03,7.59 3.47,7.59C5.6,7.6 5.51,3.22 4.58,2.02C4.31,1.68 3.93,1.48 3.49,1.48Z"
                )
            }

        override val width: Float = 6.94f
        override val height: Float = 9.07f
    }

    data object One : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M2.07,1.7C1.78,1.88 0.79,2.57 0.53,2.63C0.32,2.69 0.09,2.56 0.02,2.34C-0.06,2.05 -0.01,1.62 0.17,1.36C0.32,1.14 1.88,0.14 2.16,0.05C2.52,-0.07 3.31,-0.05 3.6,0.22C3.73,0.35 3.81,0.51 3.84,0.69C3.88,0.94 3.85,1.21 3.85,1.46C3.85,1.98 3.85,2.5 3.85,3.02C3.85,4.64 3.89,6.27 3.85,7.88C3.85,7.98 3.84,8.08 3.81,8.18C3.72,8.49 3.45,8.73 3.14,8.78C2.73,8.85 2.32,8.67 2.15,8.28C2.11,8.19 2.08,8.09 2.08,7.99C2.03,7.42 2.07,6.83 2.07,6.25C2.07,4.74 2.11,3.21 2.07,1.7Z"
                )
            }

        override val width: Float = 3.85f
        override val height: Float = 8.80f
    }

    data object Two : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M2.53,7.44C2.73,7.48 2.95,7.45 3.15,7.45C3.62,7.45 5.54,7.4 5.84,7.5C6.07,7.57 6.25,7.77 6.31,8C6.4,8.36 6.23,8.74 5.88,8.88C5.79,8.92 5.69,8.93 5.59,8.94C4.52,8.98 3.43,8.94 2.35,8.94C1.91,8.94 0.94,8.99 0.56,8.93C0.4,8.9 0.25,8.82 0.15,8.7C-0.06,8.43 -0.01,7.83 0.16,7.55C0.37,7.2 3.04,5.02 3.57,4.53C3.9,4.24 4.23,3.94 4.42,3.54C4.62,3.13 4.64,2.61 4.45,2.2C4.29,1.85 3.96,1.61 3.59,1.52C2.99,1.38 2.29,1.56 1.96,2.11C1.73,2.49 1.74,2.84 1.29,3.06C1.01,3.2 0.64,3.22 0.38,3.05C-0.32,2.58 0.32,1.45 0.72,0.99C0.93,0.75 1.19,0.55 1.47,0.39C2.22,-0.02 3.15,-0.09 3.98,0.07C4.83,0.24 5.62,0.72 6.02,1.5C6.2,1.86 6.28,2.26 6.29,2.66C6.34,4.18 5.12,5.19 4.07,6.1C3.56,6.55 3.04,6.99 2.53,7.44Z"
                )
            }

        override val width: Float = 6.34f
        override val height: Float = 8.94f
    }

    data object Three : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M4.7,4.35C4.89,4.42 5.09,4.45 5.28,4.52C5.98,4.8 6.51,5.42 6.61,6.17C7.06,9.56 0.87,10.23 0.03,6.96C-0.03,6.73 0.02,6.47 0.19,6.29C0.33,6.13 0.54,6.06 0.75,6.03C0.9,6.01 1.06,6.05 1.2,6.11C1.72,6.33 1.68,6.61 1.94,7.01C2.29,7.56 2.98,7.7 3.59,7.6C3.98,7.54 4.37,7.35 4.59,7.02C4.77,6.75 4.83,6.41 4.76,6.1C4.62,5.48 3.96,5.19 3.38,5.14C3.17,5.12 2.93,5.16 2.73,5.08C2.56,5.02 2.42,4.89 2.35,4.73C2.28,4.56 2.28,4.37 2.34,4.2C2.4,4.03 2.54,3.9 2.71,3.83C2.93,3.74 3.19,3.79 3.42,3.76C4.07,3.68 4.68,3.26 4.62,2.54C4.59,2.17 4.41,1.84 4.1,1.64C3.84,1.47 3.54,1.41 3.24,1.41C2.82,1.41 2.39,1.56 2.13,1.91C2.05,2.02 2.01,2.15 1.93,2.27C1.7,2.6 1.3,2.8 0.9,2.78C0.7,2.77 0.5,2.7 0.37,2.54C0.17,2.32 0.16,2.03 0.26,1.76C1.22,-0.73 5.76,-0.52 6.3,1.97C6.38,2.32 6.38,2.69 6.27,3.03C6.05,3.76 5.41,4.19 4.7,4.35Z"
                )
            }

        override val width: Float = 6.63f
        override val height: Float = 9.09f
    }

    data object Four : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M5.46,0.1C5.45,0.16 5.44,0.21 5.41,0.26C5.18,0.69 4.71,1.27 4.42,1.69C3.54,2.95 2.63,4.2 1.78,5.48C2.84,5.48 3.9,5.48 4.96,5.48C5.5,5.48 6.05,5.45 6.58,5.48C6.68,5.49 6.78,5.51 6.87,5.55C7.21,5.71 7.35,6.12 7.22,6.47C7.14,6.67 6.96,6.83 6.75,6.89C6.55,6.94 0.86,6.95 0.57,6.9C0.35,6.86 0.16,6.72 0.07,6.52C-0.05,6.27 -0.04,5.71 0.06,5.46C0.15,5.2 3.55,0.37 3.75,0.21C3.86,0.12 3.99,0.06 4.13,0.03C4.33,-0.02 5.12,-0.04 5.32,0.01C5.38,0.02 5.42,0.06 5.46,0.1ZM5.24,0.06C5.61,0.05 5.95,0.26 6.08,0.62C6.11,0.71 6.12,0.81 6.13,0.91C6.17,2.07 6.13,3.34 6.13,4.52C6.13,5.28 6.13,6.04 6.13,6.8C6.13,7.2 6.14,7.6 6.13,8C6.12,8.1 6.11,8.2 6.07,8.29C5.95,8.65 5.61,8.85 5.24,8.85C4.89,8.84 4.57,8.64 4.45,8.31C4.41,8.22 4.39,8.12 4.39,8.02C4.34,7.17 4.38,6.24 4.38,5.38C4.38,4.71 4.32,0.99 4.43,0.64C4.54,0.28 4.88,0.06 5.24,0.06Z"
                )
            }

        override val width: Float = 7.27f
        override val height: Float = 8.85f
    }

    data object Five : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M1.88,1.5C1.83,2.18 1.78,2.86 1.73,3.53C2.31,2.98 3.09,2.77 3.88,2.87C7.12,3.26 7.37,8.11 4.02,8.84C3.4,8.97 2.73,8.96 2.11,8.81C1.65,8.69 1.21,8.47 0.84,8.16C0.43,7.8 -0.28,6.91 0.14,6.36C0.27,6.18 0.48,6.1 0.7,6.08C0.97,6.06 1.26,6.17 1.47,6.33C1.79,6.56 1.89,6.95 2.2,7.19C3.03,7.82 4.29,7.44 4.59,6.44C4.75,5.92 4.68,5.28 4.36,4.83C3.91,4.19 2.98,4.09 2.31,4.45C1.76,4.75 1.78,5.14 0.98,5.15C0.8,5.16 0.61,5.15 0.45,5.07C0.23,4.96 0.08,4.75 0.04,4.52C-0.03,4.17 0.11,2.54 0.14,2.06C0.17,1.51 0.08,0.56 0.55,0.19C0.67,0.1 0.82,0.03 0.98,0.01C1.31,-0.03 5.13,-0.03 5.36,0.03C5.57,0.08 5.75,0.23 5.84,0.43C6.01,0.82 5.83,1.32 5.41,1.45C5.13,1.54 4.8,1.49 4.51,1.49C3.93,1.49 3.35,1.49 2.77,1.49C2.48,1.49 2.18,1.47 1.88,1.5Z"
                )
            }

        override val width: Float = 6.42f
        override val height: Float = 8.93f
    }

    data object Six : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M1.7,4.16C2.2,3.51 2.88,3.17 3.7,3.14C7.5,3.01 7.88,8.54 4.07,9.07C1.04,9.49 -0.1,7.01 0.01,4.4C0.06,3.2 0.32,1.91 1.15,1C1.67,0.42 2.39,0.1 3.15,0.02C3.78,-0.04 4.45,0.03 5.03,0.3C5.56,0.54 6.49,1.29 6.47,1.94C6.47,2.16 6.34,2.37 6.14,2.47C5.71,2.69 5.17,2.56 4.84,2.24C4.56,1.97 4.5,1.72 4.1,1.56C3.82,1.45 3.51,1.44 3.21,1.49C1.97,1.69 1.72,3.12 1.7,4.16ZM3.52,4.49C1.48,4.46 1.45,7.63 3.54,7.63C3.82,7.63 4.09,7.54 4.32,7.38C5.53,6.55 5.04,4.52 3.52,4.49Z"
                )
            }

        override val width: Float = 6.75f
        override val height: Float = 9.11f
    }

    data object Seven : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M4.25,1.54C3.69,1.54 0.78,1.6 0.47,1.49C0.05,1.32 -0.12,0.78 0.1,0.39C0.18,0.23 0.33,0.11 0.5,0.05C0.82,-0.06 2.28,0 2.71,0C3.35,0 3.99,0 4.63,0C4.93,0 5.24,-0.03 5.53,0.02C5.67,0.04 5.8,0.1 5.91,0.19C6.2,0.46 6.21,1.2 6.11,1.56C6.04,1.8 5.89,2.04 5.77,2.26C5.54,2.73 5.31,3.19 5.07,3.66C4.3,5.19 3.56,6.75 2.75,8.27C2.69,8.38 2.63,8.47 2.54,8.56C2.27,8.81 1.56,8.91 1.24,8.72C1.04,8.61 0.93,8.39 0.97,8.17C1.01,7.88 1.41,7.22 1.55,6.93C1.85,6.33 4.23,1.74 4.25,1.54Z"
                )
            }

        override val width: Float = 6.15f
        override val height: Float = 8.80f
    }

    data object Eight : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M2.13,4.37C1.24,4.22 0.45,3.67 0.31,2.73C-0.15,-0.38 5.29,-0.96 6.27,1.59C6.44,2.02 6.46,2.51 6.34,2.95C6.12,3.78 5.37,4.22 4.58,4.37C5.8,4.54 6.77,5.37 6.71,6.68C6.69,7.21 6.48,7.69 6.12,8.08C4.57,9.73 0.1,9.4 0,6.65C-0.01,6.14 0.13,5.65 0.44,5.25C0.83,4.76 1.5,4.38 2.13,4.37ZM3.38,5.11C1.48,5.08 1.29,7.59 3.18,7.73C5.34,7.89 5.41,5.13 3.38,5.11ZM3.35,1.36C1.62,1.37 1.61,3.74 3.35,3.74C5.08,3.73 5.07,1.36 3.35,1.36Z"
                )
            }

        override val width: Float = 6.71f
        override val height: Float = 9.07f
    }

    data object Nine : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M5.04,4.95C4.46,5.66 3.86,5.95 2.93,5.95C-0.84,5.92 -1.07,0.42 2.82,0.02C5.76,-0.28 6.84,2.13 6.75,4.67C6.71,5.87 6.44,7.16 5.63,8.08C5.1,8.68 4.37,9.02 3.58,9.09C2.95,9.15 2.28,9.07 1.7,8.81C1.17,8.56 0.24,7.82 0.26,7.17C0.26,6.95 0.39,6.74 0.59,6.64C1.02,6.42 1.56,6.55 1.9,6.87C2.18,7.13 2.24,7.39 2.64,7.54C2.92,7.65 3.23,7.67 3.52,7.62C4.77,7.42 5.03,6 5.04,4.95ZM3.27,1.48C1.24,1.48 1.25,4.64 3.32,4.59C5.27,4.54 5.24,1.47 3.27,1.48Z"
                )
            }

        override val width: Float = 6.75f
        override val height: Float = 9.11f
    }
}
