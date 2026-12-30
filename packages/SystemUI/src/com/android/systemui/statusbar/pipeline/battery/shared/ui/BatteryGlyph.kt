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
 * The digits here are those of Fundamental Sans (opsz 14, wght 700, ROND 100), 8.8 high, and with
 * the space that they have around them in the font.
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

    /** The space at both sides. */
    val before: Float
        get() = 0.4f

    val after: Float
        get() = 0.4f

    fun spaceTo(next: BatteryGlyph): Float =
        after +
            next.before -
            when {
                this == Seven && next == Four -> 0.69f
                this == Four && next == One -> 0.45f
                else -> 0f
            }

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
                    "M3.48 8.91Q2.86 8.91 2.33 8.7Q1.8 8.49 1.37 8.1Q0.94 7.71 0.63 7.16Q0.33 6.61 0.16 5.93Q0 5.25 0 4.46Q0 3.67 0.16 2.99Q0.33 2.31 0.64 1.76Q0.94 1.21 1.37 0.82Q1.8 0.42 2.33 0.21Q2.86 0 3.48 0Q4.09 0 4.62 0.21Q5.15 0.42 5.58 0.82Q6.01 1.21 6.32 1.76Q6.62 2.31 6.79 2.99Q6.95 3.68 6.95 4.46Q6.95 5.25 6.79 5.93Q6.62 6.61 6.32 7.16Q6.01 7.71 5.58 8.1Q5.15 8.49 4.62 8.7Q4.09 8.91 3.48 8.91ZM3.48 7.44Q3.77 7.44 4.03 7.3Q4.28 7.16 4.48 6.9Q4.69 6.64 4.83 6.27Q4.98 5.9 5.06 5.45Q5.14 4.99 5.14 4.46Q5.14 3.93 5.06 3.47Q4.98 3.01 4.83 2.64Q4.69 2.27 4.48 2.01Q4.28 1.75 4.03 1.61Q3.77 1.46 3.48 1.46Q3.18 1.46 2.93 1.61Q2.67 1.75 2.47 2.01Q2.26 2.27 2.12 2.64Q1.97 3.01 1.89 3.47Q1.82 3.93 1.82 4.46Q1.82 4.99 1.89 5.45Q1.97 5.9 2.12 6.27Q2.26 6.64 2.47 6.9Q2.67 7.16 2.92 7.3Q3.18 7.44 3.48 7.44Z"
                )
            }

        override val width: Float = 6.95f
        override val height: Float = 8.91f
        override val before: Float = 0.54f
        override val after: Float = 0.54f
    }

    data object One : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M2.19 0H2.95Q3.13 0 3.28 0.07Q3.44 0.14 3.56 0.26Q3.68 0.38 3.75 0.53Q3.82 0.69 3.82 0.87V7.92Q3.82 8.1 3.75 8.26Q3.68 8.42 3.56 8.55Q3.44 8.67 3.28 8.74Q3.12 8.8 2.93 8.8Q2.75 8.8 2.59 8.74Q2.43 8.67 2.31 8.55Q2.19 8.42 2.12 8.26Q2.05 8.1 2.05 7.92V1.57H1.99L1.05 2.24Q0.92 2.33 0.77 2.36Q0.63 2.38 0.49 2.34Q0.35 2.3 0.24 2.21Q0.13 2.12 0.07 1.99Q0 1.86 0 1.69Q0 1.53 0.08 1.38Q0.15 1.24 0.29 1.15L1.69 0.15Q1.92 0 2.19 0Z"
                )
            }

        override val width: Float = 3.82f
        override val height: Float = 8.80f
        override val before: Float = 0.57f
        override val after: Float = 0.90f
    }

    data object Two : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M6.15 8.05Q6.15 8.21 6.09 8.34Q6.03 8.47 5.93 8.58Q5.83 8.68 5.7 8.74Q5.56 8.79 5.41 8.79H0.86Q0.68 8.79 0.53 8.73Q0.37 8.66 0.25 8.54Q0.13 8.42 0.07 8.27Q0 8.11 0 7.94V7.88Q0 7.69 0.08 7.53Q0.15 7.36 0.29 7.24L3.08 4.62Q3.31 4.39 3.51 4.19Q3.7 3.99 3.85 3.8Q4 3.61 4.1 3.43Q4.2 3.24 4.25 3.06Q4.3 2.88 4.3 2.68Q4.3 2.41 4.2 2.19Q4.1 1.96 3.91 1.79Q3.73 1.63 3.49 1.54Q3.24 1.45 2.96 1.45Q2.96 1.45 2.96 1.45Q2.8 1.45 2.63 1.5Q2.47 1.55 2.31 1.64Q2.1 1.77 1.92 1.96Q1.86 2.02 1.82 2.07Q1.78 2.11 1.76 2.15Q1.73 2.19 1.7 2.23Q1.68 2.27 1.65 2.32Q1.57 2.46 1.45 2.57Q1.33 2.67 1.2 2.73Q1.07 2.79 0.94 2.79Q0.78 2.79 0.64 2.72Q0.5 2.66 0.4 2.55Q0.3 2.44 0.24 2.3Q0.18 2.15 0.18 1.99Q0.18 1.89 0.21 1.77Q0.24 1.66 0.28 1.54Q0.33 1.42 0.4 1.3Q0.46 1.19 0.54 1.08Q0.7 0.87 0.91 0.69Q1.12 0.52 1.36 0.39Q1.6 0.26 1.87 0.17Q2.14 0.09 2.42 0.04Q2.7 0 2.97 0Q3.5 0 3.96 0.13Q4.43 0.25 4.81 0.48Q5.19 0.72 5.46 1.04Q5.74 1.35 5.89 1.74Q6.04 2.13 6.04 2.57Q6.04 2.84 5.97 3.12Q5.91 3.39 5.76 3.7Q5.61 4 5.35 4.34Q5.09 4.68 4.71 5.09Q4.32 5.5 3.79 5.99L2.49 7.25V7.31H5.41Q5.56 7.31 5.7 7.37Q5.83 7.43 5.93 7.53Q6.03 7.63 6.09 7.76Q6.15 7.9 6.15 8.05Z"
                )
            }

        override val width: Float = 6.15f
        override val height: Float = 8.79f
        override val before: Float = 0.71f
        override val after: Float = 0.65f
    }

    data object Three : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M4.23 4.34Q4.7 4.41 5.06 4.58Q5.42 4.76 5.67 5.03Q5.92 5.3 6.04 5.64Q6.17 5.98 6.17 6.36Q6.17 6.8 6 7.18Q5.84 7.57 5.54 7.88Q5.24 8.2 4.83 8.43Q4.42 8.66 3.92 8.79Q3.42 8.91 2.86 8.91Q2.61 8.91 2.36 8.88Q2.1 8.85 1.85 8.79Q1.61 8.73 1.37 8.64Q1.14 8.55 0.94 8.43Q0.73 8.31 0.56 8.15Q0.47 8.07 0.39 7.98Q0.31 7.89 0.24 7.79Q0.17 7.69 0.11 7.58Q0.06 7.47 0.03 7.36Q0 7.25 0 7.14Q0 6.98 0.05 6.84Q0.11 6.7 0.21 6.59Q0.31 6.48 0.44 6.42Q0.58 6.35 0.75 6.35Q0.85 6.35 0.97 6.4Q1.08 6.45 1.2 6.54Q1.32 6.62 1.42 6.74Q1.45 6.78 1.48 6.81Q1.51 6.84 1.54 6.87Q1.58 6.91 1.62 6.94Q1.66 6.98 1.73 7.03Q1.83 7.11 1.94 7.17Q2.05 7.24 2.17 7.29Q2.34 7.37 2.52 7.41Q2.7 7.45 2.87 7.45Q2.87 7.45 2.87 7.45Q3.12 7.45 3.34 7.39Q3.56 7.33 3.74 7.23Q3.92 7.12 4.05 6.97Q4.19 6.82 4.26 6.64Q4.33 6.46 4.33 6.25Q4.33 6.04 4.25 5.86Q4.18 5.67 4.03 5.52Q3.89 5.37 3.69 5.26Q3.48 5.14 3.24 5.08Q2.99 5.02 2.7 5.02H2.56Q2.38 5.02 2.23 4.94Q2.08 4.85 1.99 4.7Q1.91 4.55 1.91 4.37Q1.91 4.19 1.99 4.04Q2.08 3.89 2.23 3.8Q2.38 3.72 2.56 3.72H2.7Q3.01 3.72 3.27 3.63Q3.53 3.54 3.73 3.38Q3.92 3.22 4.03 3.01Q4.14 2.79 4.14 2.54Q4.14 2.3 4.05 2.09Q3.95 1.89 3.78 1.73Q3.61 1.58 3.38 1.5Q3.15 1.41 2.88 1.41Q2.88 1.41 2.88 1.41Q2.72 1.41 2.55 1.45Q2.38 1.5 2.21 1.57Q2.11 1.63 2 1.69Q1.89 1.76 1.8 1.84Q1.74 1.89 1.7 1.93Q1.65 1.96 1.62 2Q1.59 2.03 1.56 2.06Q1.54 2.1 1.5 2.14Q1.36 2.31 1.18 2.42Q1 2.53 0.85 2.53Q0.64 2.53 0.48 2.42Q0.31 2.32 0.22 2.14Q0.13 1.97 0.13 1.77Q0.13 1.67 0.16 1.57Q0.19 1.46 0.23 1.36Q0.28 1.26 0.34 1.17Q0.4 1.07 0.47 0.98Q0.54 0.9 0.62 0.82Q0.83 0.62 1.09 0.46Q1.36 0.31 1.66 0.2Q1.96 0.1 2.27 0.05Q2.59 0 2.89 0Q3.4 0 3.85 0.12Q4.3 0.25 4.67 0.47Q5.03 0.69 5.3 1Q5.56 1.3 5.71 1.67Q5.85 2.03 5.85 2.44Q5.85 2.78 5.73 3.09Q5.62 3.39 5.4 3.64Q5.19 3.88 4.89 4.05Q4.59 4.21 4.23 4.28Z"
                )
            }

        override val width: Float = 6.17f
        override val height: Float = 8.91f
        override val before: Float = 0.97f
        override val after: Float = 0.54f
    }

    data object Four : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M6.24 7.12H0.73Q0.58 7.12 0.44 7.06Q0.31 7.01 0.21 6.91Q0.11 6.81 0.06 6.67Q0 6.54 0 6.39V5.97Q0 5.76 0.11 5.58L3.42 0.34Q3.52 0.18 3.69 0.09Q3.85 0 4.04 0H4.83V1.91H4.12L1.79 5.65V5.72H6.24Q6.43 5.72 6.59 5.82Q6.75 5.91 6.84 6.07Q6.94 6.23 6.94 6.42Q6.94 6.61 6.84 6.77Q6.75 6.93 6.59 7.02Q6.43 7.12 6.24 7.12ZM5 8.79Q4.83 8.79 4.67 8.72Q4.52 8.65 4.4 8.54Q4.29 8.42 4.22 8.27Q4.15 8.11 4.15 7.94V6.71L4.19 6.09V0H5.13Q5.28 0 5.41 0.06Q5.54 0.11 5.64 0.21Q5.74 0.31 5.8 0.44Q5.85 0.58 5.85 0.73V7.94Q5.85 8.11 5.79 8.27Q5.72 8.42 5.61 8.54Q5.49 8.65 5.33 8.72Q5.18 8.79 5 8.79Z"
                )
            }

        override val width: Float = 6.94f
        override val height: Float = 8.79f
        override val before: Float = 0.59f
        override val after: Float = 0.53f
    }

    data object Five : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M1.67 3.66Q1.78 3.51 1.96 3.37Q2.14 3.24 2.37 3.14Q2.6 3.04 2.85 2.99Q3.11 2.93 3.38 2.93Q3.84 2.93 4.25 3.08Q4.66 3.22 5 3.47Q5.34 3.73 5.59 4.09Q5.83 4.44 5.97 4.87Q6.1 5.3 6.1 5.79Q6.1 6.3 5.95 6.75Q5.79 7.21 5.5 7.58Q5.21 7.95 4.81 8.23Q4.41 8.5 3.92 8.65Q3.44 8.79 2.88 8.79Q2.59 8.79 2.28 8.75Q1.97 8.7 1.68 8.6Q1.39 8.5 1.13 8.35Q0.87 8.2 0.66 8.01Q0.58 7.92 0.5 7.83Q0.42 7.74 0.36 7.64Q0.29 7.54 0.24 7.44Q0.19 7.33 0.17 7.23Q0.14 7.12 0.14 7.02Q0.13 6.86 0.19 6.72Q0.24 6.58 0.34 6.47Q0.44 6.36 0.57 6.3Q0.71 6.23 0.87 6.23Q1.04 6.23 1.22 6.34Q1.41 6.45 1.55 6.63Q1.59 6.67 1.62 6.7Q1.64 6.74 1.67 6.77Q1.71 6.8 1.75 6.84Q1.79 6.88 1.85 6.93Q2.04 7.09 2.25 7.2Q2.41 7.28 2.57 7.32Q2.73 7.36 2.88 7.36Q2.88 7.36 2.88 7.36Q3.14 7.36 3.36 7.29Q3.58 7.21 3.77 7.07Q3.95 6.94 4.09 6.75Q4.22 6.56 4.29 6.33Q4.37 6.1 4.37 5.83Q4.37 5.57 4.29 5.33Q4.22 5.1 4.08 4.9Q3.94 4.71 3.76 4.57Q3.57 4.43 3.34 4.35Q3.11 4.28 2.85 4.28Q2.82 4.28 2.78 4.28Q2.74 4.28 2.7 4.28Q2.67 4.29 2.63 4.29Q2.59 4.3 2.55 4.3Q2.48 4.31 2.4 4.33Q2.37 4.34 2.33 4.35Q2.3 4.36 2.27 4.37Q2.24 4.38 2.21 4.39Q2.18 4.4 2.15 4.41Q2.12 4.42 2.08 4.43Q2.05 4.45 2.01 4.47Q1.97 4.49 1.91 4.51Q1.64 4.66 1.42 4.72Q1.2 4.79 1.06 4.76L0.62 4.69Q0.48 4.66 0.36 4.59Q0.24 4.51 0.16 4.4Q0.07 4.29 0.03 4.16Q-0.01 4.03 0 3.88L0.3 0.69Q0.32 0.49 0.42 0.34Q0.53 0.18 0.69 0.09Q0.86 0 1.05 0H4.88Q5.03 0 5.17 0.06Q5.3 0.12 5.41 0.22Q5.51 0.32 5.57 0.46Q5.62 0.59 5.62 0.75Q5.62 0.9 5.57 1.04Q5.51 1.17 5.41 1.27Q5.3 1.38 5.17 1.43Q5.03 1.49 4.88 1.49H1.84L1.62 3.66Z"
                )
            }

        override val width: Float = 6.10f
        override val height: Float = 8.79f
        override val before: Float = 0.78f
        override val after: Float = 0.55f
    }

    data object Six : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M3.97 3.1Q4.42 3.1 4.82 3.24Q5.22 3.38 5.55 3.64Q5.89 3.89 6.13 4.24Q6.37 4.59 6.51 5.01Q6.64 5.44 6.64 5.91Q6.64 6.42 6.48 6.87Q6.33 7.32 6.04 7.7Q5.75 8.07 5.35 8.34Q4.95 8.61 4.46 8.76Q3.98 8.91 3.43 8.91Q2.9 8.91 2.4 8.73Q1.9 8.55 1.46 8.2Q1.03 7.85 0.7 7.34Q0.37 6.83 0.19 6.16Q0 5.49 0 4.68Q0 4 0.12 3.39Q0.24 2.78 0.46 2.25Q0.68 1.73 0.99 1.32Q1.3 0.9 1.69 0.61Q2.08 0.31 2.54 0.16Q2.99 0 3.5 0Q3.77 0 4.05 0.05Q4.33 0.1 4.6 0.19Q4.87 0.29 5.11 0.43Q5.35 0.57 5.55 0.76Q5.65 0.85 5.75 0.96Q5.84 1.07 5.91 1.19Q5.99 1.31 6.04 1.43Q6.08 1.55 6.1 1.67Q6.12 1.83 6.07 1.98Q6.03 2.13 5.93 2.25Q5.84 2.36 5.7 2.43Q5.56 2.5 5.39 2.5Q5.26 2.5 5.08 2.4Q4.9 2.3 4.75 2.13Q4.71 2.1 4.68 2.06Q4.65 2.03 4.62 2Q4.59 1.97 4.55 1.94Q4.51 1.9 4.45 1.86Q4.35 1.78 4.25 1.72Q4.15 1.66 4.05 1.61Q3.91 1.53 3.76 1.49Q3.62 1.45 3.5 1.45Q3.5 1.45 3.5 1.45Q3.18 1.45 2.91 1.59Q2.64 1.73 2.42 1.98Q2.2 2.24 2.05 2.59Q1.89 2.94 1.81 3.38Q1.73 3.82 1.73 4.33H1.79Q1.94 4.04 2.17 3.81Q2.4 3.59 2.68 3.43Q2.97 3.27 3.3 3.19Q3.63 3.1 3.97 3.1ZM3.41 7.57Q3.67 7.57 3.9 7.49Q4.13 7.41 4.31 7.26Q4.5 7.11 4.64 6.91Q4.78 6.71 4.85 6.46Q4.93 6.22 4.93 5.95Q4.93 5.68 4.85 5.44Q4.78 5.2 4.64 5Q4.51 4.8 4.32 4.66Q4.13 4.51 3.91 4.43Q3.68 4.35 3.43 4.35Q3.17 4.35 2.95 4.43Q2.72 4.52 2.53 4.67Q2.34 4.82 2.2 5.02Q2.06 5.22 1.99 5.46Q1.91 5.7 1.91 5.96Q1.91 6.29 2.03 6.58Q2.14 6.87 2.35 7.09Q2.55 7.32 2.82 7.44Q3.1 7.57 3.41 7.57Z"
                )
            }

        override val width: Float = 6.64f
        override val height: Float = 8.91f
        override val before: Float = 0.54f
        override val after: Float = 0.54f
    }

    data object Seven : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M1.88 8.8Q1.7 8.8 1.54 8.73Q1.39 8.66 1.27 8.54Q1.16 8.41 1.1 8.26Q1.04 8.1 1.05 7.93Q1.06 7.76 1.14 7.6L4.2 1.55V1.49H0.75Q0.59 1.49 0.46 1.43Q0.32 1.38 0.22 1.27Q0.12 1.17 0.06 1.04Q0 0.9 0 0.75Q0 0.59 0.06 0.46Q0.12 0.32 0.22 0.22Q0.32 0.12 0.46 0.06Q0.59 0 0.75 0H5.24Q5.41 0 5.56 0.06Q5.71 0.13 5.83 0.24Q5.94 0.36 6 0.51Q6.07 0.66 6.07 0.83V1.32Q6.07 1.52 5.98 1.7L2.62 8.35Q2.52 8.55 2.32 8.68Q2.12 8.8 1.88 8.8Z"
                )
            }

        override val width: Float = 6.07f
        override val height: Float = 8.80f
        override val before: Float = 0.44f
        override val after: Float = 0.44f
    }

    data object Eight : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M3.32 8.91Q2.76 8.91 2.26 8.79Q1.75 8.67 1.34 8.45Q0.93 8.22 0.63 7.92Q0.33 7.61 0.16 7.25Q0 6.88 0 6.46Q0 6.08 0.14 5.72Q0.28 5.36 0.54 5.07Q0.79 4.77 1.13 4.58Q1.47 4.38 1.87 4.31V4.26Q1.52 4.19 1.24 4.01Q0.95 3.82 0.74 3.56Q0.54 3.3 0.43 2.99Q0.31 2.67 0.31 2.33Q0.31 1.94 0.46 1.58Q0.61 1.23 0.88 0.94Q1.16 0.65 1.53 0.44Q1.91 0.23 2.36 0.12Q2.82 0 3.32 0Q3.83 0 4.29 0.12Q4.74 0.23 5.12 0.44Q5.49 0.65 5.77 0.94Q6.04 1.23 6.19 1.59Q6.34 1.94 6.34 2.33Q6.34 2.67 6.23 2.99Q6.11 3.3 5.9 3.57Q5.7 3.83 5.41 4.01Q5.13 4.19 4.79 4.26V4.31Q5.18 4.38 5.52 4.58Q5.86 4.77 6.11 5.07Q6.37 5.36 6.51 5.72Q6.66 6.08 6.66 6.46Q6.66 6.88 6.49 7.25Q6.33 7.61 6.03 7.92Q5.73 8.22 5.31 8.45Q4.9 8.67 4.39 8.79Q3.89 8.91 3.32 8.91ZM3.32 7.61Q3.58 7.61 3.81 7.55Q4.03 7.48 4.22 7.37Q4.41 7.25 4.54 7.09Q4.67 6.93 4.75 6.74Q4.82 6.54 4.82 6.32Q4.82 6.1 4.74 5.9Q4.67 5.7 4.53 5.54Q4.4 5.37 4.21 5.25Q4.03 5.13 3.8 5.07Q3.58 5 3.32 5Q3.07 5 2.85 5.07Q2.62 5.13 2.44 5.25Q2.25 5.37 2.12 5.54Q1.98 5.7 1.91 5.9Q1.83 6.1 1.83 6.32Q1.83 6.54 1.91 6.74Q1.98 6.93 2.11 7.09Q2.24 7.25 2.43 7.37Q2.61 7.48 2.84 7.55Q3.07 7.61 3.32 7.61ZM3.32 3.71Q3.54 3.71 3.74 3.65Q3.93 3.59 4.09 3.49Q4.25 3.38 4.37 3.23Q4.49 3.08 4.55 2.9Q4.61 2.72 4.61 2.52Q4.61 2.32 4.55 2.14Q4.49 1.96 4.37 1.82Q4.26 1.67 4.1 1.56Q3.94 1.46 3.74 1.4Q3.54 1.34 3.32 1.34Q3.11 1.34 2.91 1.4Q2.72 1.46 2.56 1.56Q2.4 1.67 2.28 1.81Q2.17 1.96 2.1 2.14Q2.04 2.32 2.04 2.52Q2.04 2.72 2.1 2.9Q2.17 3.08 2.28 3.23Q2.4 3.38 2.56 3.49Q2.72 3.59 2.91 3.65Q3.11 3.71 3.32 3.71Z"
                )
            }

        override val width: Float = 6.66f
        override val height: Float = 8.91f
        override val before: Float = 0.54f
        override val after: Float = 0.54f
    }

    data object Nine : BatteryGlyph {
        override val path: Path =
            Path().apply {
                addSvg(
                    "M3.22 0Q3.66 0 4.08 0.12Q4.5 0.24 4.88 0.48Q5.27 0.72 5.59 1.07Q5.91 1.43 6.14 1.9Q6.38 2.37 6.51 2.95Q6.64 3.54 6.64 4.24Q6.64 4.92 6.52 5.53Q6.4 6.15 6.18 6.67Q5.96 7.19 5.65 7.61Q5.34 8.03 4.95 8.32Q4.56 8.62 4.11 8.78Q3.65 8.93 3.15 8.93Q2.87 8.93 2.58 8.88Q2.3 8.83 2.02 8.73Q1.75 8.63 1.5 8.49Q1.26 8.34 1.06 8.15Q0.96 8.05 0.87 7.94Q0.78 7.83 0.71 7.71Q0.64 7.6 0.59 7.48Q0.55 7.36 0.53 7.24Q0.52 7.08 0.56 6.93Q0.6 6.78 0.7 6.66Q0.79 6.55 0.93 6.48Q1.07 6.41 1.24 6.41Q1.38 6.41 1.56 6.51Q1.74 6.61 1.89 6.78Q1.93 6.82 1.96 6.85Q1.99 6.89 2.02 6.92Q2.05 6.95 2.09 6.98Q2.14 7.02 2.2 7.07Q2.29 7.14 2.39 7.21Q2.49 7.27 2.59 7.32Q2.74 7.4 2.88 7.44Q3.02 7.48 3.15 7.48Q3.15 7.48 3.15 7.48Q3.46 7.48 3.74 7.34Q4.01 7.2 4.22 6.95Q4.44 6.69 4.6 6.34Q4.75 5.98 4.83 5.54Q4.91 5.1 4.91 4.59H4.86Q4.71 4.87 4.48 5.1Q4.25 5.33 3.96 5.48Q3.67 5.64 3.34 5.73Q3.02 5.81 2.68 5.81Q2.23 5.81 1.82 5.68Q1.42 5.54 1.09 5.28Q0.75 5.03 0.51 4.68Q0.27 4.33 0.13 3.91Q0 3.48 0 3.01Q0 2.5 0.15 2.05Q0.31 1.6 0.59 1.22Q0.88 0.85 1.28 0.57Q1.67 0.29 2.17 0.14Q2.66 0 3.22 0ZM3.21 4.56Q3.47 4.56 3.7 4.48Q3.93 4.4 4.12 4.25Q4.31 4.1 4.44 3.89Q4.58 3.69 4.66 3.45Q4.73 3.21 4.73 2.95Q4.73 2.62 4.62 2.34Q4.5 2.05 4.3 1.83Q4.09 1.61 3.82 1.48Q3.54 1.35 3.23 1.35Q2.97 1.35 2.75 1.44Q2.52 1.52 2.33 1.66Q2.14 1.81 2 2.01Q1.87 2.21 1.79 2.45Q1.72 2.7 1.72 2.96Q1.72 3.23 1.79 3.47Q1.86 3.71 2 3.91Q2.14 4.11 2.32 4.26Q2.51 4.4 2.73 4.48Q2.96 4.56 3.21 4.56Z"
                )
            }

        override val width: Float = 6.64f
        override val height: Float = 8.93f
        override val before: Float = 0.54f
        override val after: Float = 0.54f
    }
}
