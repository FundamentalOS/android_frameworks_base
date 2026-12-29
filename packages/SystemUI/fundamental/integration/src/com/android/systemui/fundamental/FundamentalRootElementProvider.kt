/*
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

package com.android.systemui.fundamental

import android.content.Context
import androidx.annotation.DimenRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.BaseContentScope
import com.android.compose.animation.scene.ContentScope
import com.android.compose.animation.scene.ElementContentScope
import com.android.compose.animation.scene.ElementKey
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.fundamental.editor.LockscreenEditorHost
import com.android.systemui.keyguard.ui.composable.LockscreenTouchHandling
import com.android.systemui.keyguard.ui.composable.elements.LockIconAlignmentLines
import com.android.systemui.keyguard.ui.composable.trackBurnInParameters
import com.android.systemui.keyguard.ui.viewmodel.AodBurnInViewModel
import com.android.systemui.keyguard.ui.viewmodel.KeyguardClockViewModel
import com.android.systemui.keyguard.ui.viewmodel.LockscreenRootViewModel
import com.android.systemui.keyguard.ui.viewmodel.LockscreenUpperRegionViewModel
import com.android.systemui.lifecycle.rememberViewModel
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementContext
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys.LockIcon
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys.MediaCarousel
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys.Notifications
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys.Region
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys.Shortcuts
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenMovableParentKeys.UpperRegion.NarrowLayout
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope.Companion.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope.Companion.NestedScenes
import com.android.systemui.res.R
import com.android.systemui.scene.shared.model.Overlays
import com.android.systemui.shade.ShadeDisplayAware
import javax.inject.Inject
import org.fundamentalos.lockscreen.clock.ClockPart
import org.fundamentalos.lockscreen.editor.EditorScreen
import org.fundamentalos.lockscreen.layout.LockscreenFrame
import org.fundamentalos.lockscreen.layout.drawIn
import org.fundamentalos.lockscreen.layout.rememberBackdropState
import org.fundamentalos.lockscreen.layout.topShade
import org.fundamentalos.lockscreen.part.DatePart
import org.fundamentalos.lockscreen.part.LockPart
import org.fundamentalos.lockscreen.part.STATUS_HEIGHT
import org.fundamentalos.lockscreen.part.cornerButton
import org.fundamentalos.lockscreen.widget.LocalAppContext
import org.fundamentalos.lockscreen.widget.WidgetsPart
import org.fundamentalos.ui.material.LocalBackdrop

private val LocalOthersAlpha = compositionLocalOf<State<Float>> { mutableFloatStateOf(1f) }

/** In milliseconds. */
private const val OTHERS_MILLIS = 200

/**
 * The layout of our lock screen. The regions keep the keys of AOSP, because the transitions to the home screen, the
 * bouncer, the shade and so on move and fade them by those. Both regions fill the window, and what is in them goes
 * where [LockscreenFrame] says, so that this and the editor always look the same.
 */
@SysUISingleton
class FundamentalRootElementProvider
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    private val modelFactory: FundamentalLockscreenViewModel.Factory,
    private val rootViewModelFactory: LockscreenRootViewModel.Factory,
    private val upperRegionViewModelFactory: LockscreenUpperRegionViewModel.Factory,
    private val aodBurnInViewModel: AodBurnInViewModel,
    private val keyguardClockViewModel: KeyguardClockViewModel,
    private val press: LockscreenPress,
) : LockscreenElementProvider {
    override val elements: List<LockscreenElement> by lazy {
        listOf(
            Element(LockscreenElementKeys.Root) { Root() },
            Element(Region.Upper) { Upper() },
            Element(Region.Lower) { Lower() },
        )
    }

    private inner class Element(
        override val key: ElementKey,
        private val content: @Composable LockscreenScope<ElementContentScope>.() -> Unit,
    ) : LockscreenElement {
        override val context = this@FundamentalRootElementProvider.context
        override val source = ElementSource.VENDOR

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() = content()
    }

    /** One layer on top of the other. */
    @Composable
    private fun LockscreenScope<ContentScope>.Root() {
        val model = rememberViewModel("FundamentalLockscreen") { modelFactory.create() }
        // Of this one only the touch handling and what it tells others about the layout is used.
        val system = rememberViewModel("LockscreenRoot-viewModel") { rootViewModelFactory.create() }
        val lit = rememberBackdropState(model.backdrop, model, model.isDozeWallpaper)
        val host = rememberLockscreenHost(model)
        val isBlurredBehindShade = booleanResource(R.bool.config_supportBlurredWallpaper)
        val nonAuthUI = context.nonAuthUI
        ReportLayout(system, host.frame)
        val others = othersAlpha(model)

        LockscreenTouchHandling(
            system.touchHandlingFactory,
            Modifier.fillMaxSize()
                .onPlaced { lit.coordinates = it }
                .graphicsLayer { alpha = if (contentScope.isHidden(isBlurredBehindShade)) 0f else 1f }
                .then(press.modifier),
            onLongPress = model::onLongPress,
            isEnabled = model.editor == null,
        ) {
            CompositionLocalProvider(LocalBackdrop provides lit, LocalLockscreenHost provides host, LocalOthersAlpha provides others) {
                with(scopeFactory.create(contentScope, context.forElements(system))) {
                    LockscreenElement(Region.Upper, Modifier.fillMaxSize().then(nonAuthUI))
                    // Here are the messages about the fingerprint and the face, so it stays when only those are to be
                    // seen.
                    LockscreenElement(Region.Lower, Modifier.fillMaxSize())
                    // Above both, so that nothing lies on top of the sensor. It does not move with the rest.
                    LockscreenElement(LockIcon, Modifier.placeAtSensor(host.sensor).unlessEdited(model))
                    model.editor?.let { Editor(it, model) }
                    LockscreenElement(LockscreenElementKeys.StatusBar)
                }
            }
        }
    }

    /** Takes every touch, also where there is nothing to edit. */
    @Composable
    private fun Editor(editor: LockscreenEditorHost, model: FundamentalLockscreenViewModel) =
        key(editor) {
            val touches =
                Modifier.pointerInput(editor) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            editor.onTouch()
                        }
                    }
                }
            Box(Modifier.fillMaxSize().then(touches)) {
                CompositionLocalProvider(LocalAppContext provides model.appContext) { EditorScreen(editor) }
            }
        }

    /** What cannot be edited fades out for the editor. The notifications are a view that has to be told. */
    @Composable
    private fun othersAlpha(model: FundamentalLockscreenViewModel): State<Float> {
        val alpha = animateFloatAsState(if (model.hidesOthers) 0f else 1f, tween(OTHERS_MILLIS))
        LaunchedEffect(alpha) { snapshotFlow { alpha.value }.collect(model::onOthersAlpha) }
        DisposableEffect(model) { onDispose { model.onOthersAlpha(1f) } }
        return alpha
    }

    @Composable
    private fun Modifier.fadeWithOthers(): Modifier {
        val others = LocalOthersAlpha.current
        return graphicsLayer { alpha = others.value }
    }

    /** From the frame on in which the editor draws the same. */
    @Composable
    private fun Modifier.unlessEdited(model: FundamentalLockscreenViewModel): Modifier =
        graphicsLayer { alpha = if (model.isEditorShown) 0f else 1f }
            .then(if (model.isEditorShown) Modifier.clearAndSetSemantics {} else Modifier)

    /** Lock, date, clock, widgets, and what the system draws below them. */
    @Composable
    private fun LockscreenScope<ContentScope>.Upper() {
        val host = LocalLockscreenHost.current
        val model = host.model
        val f = host.frame
        // The shade is behind the layer that moves, so it stays where it is.
        val shade = model.backdrop?.let { b -> Modifier.topShade(b) { 1 - model.clock.doze() } } ?: Modifier
        Box(Modifier.fillMaxSize().unlessEdited(model).then(shade))
        Box(Modifier.fillMaxSize().then(host.drawIn)) {
            Box(Modifier.fillMaxSize().unlessEdited(model)) {
                LockPart(f, model, onTap = model::onLockTap)
                DatePart(f, model)
                ClockPart(f, model)
                CompositionLocalProvider(LocalAppContext provides model.appContext) {
                    WidgetsPart(f, model, onTap = model::onWidgetTap)
                }
            }
            // The icons of the always-on display may only be in one of these scenes. Ours is always the one with the
            // small clock, whatever size the setting says: with the large one there would be no room below it.
            NestedScenes(
                NarrowLayout.SmallClock,
                {},
                Modifier.offset(y = f.listTop)
                    .fadeWithOthers()
                    .fillMaxWidth()
                    .height((f.contentBottom - f.listTop).coerceAtLeast(0.dp)),
                "FundamentalLockscreen",
            ) {
                scene(NarrowLayout.SmallClock) { SystemContent(f) }
            }
        }
    }

    /** The media player, and in the rest of the space the notifications or, on the always-on display, their icons. */
    @Composable
    private fun LockscreenScope<ContentScope>.SystemContent(f: LockscreenFrame) {
        val viewModel = rememberViewModel("LockscreenUpperRegion") { upperRegionViewModelFactory.create() }
        val below = dimensionResource(R.dimen.notification_section_divider_height_lockscreen)
        Column(Modifier.fillMaxSize()) {
            LockscreenElement(MediaCarousel, Modifier.fillMaxWidth().padding(start = f.side, end = f.side, bottom = below))
            Box(Modifier.fillMaxSize()) {
                Column {
                    // Both have a margin of their own, which counts towards ours.
                    val card = f.side.without(R.dimen.notification_side_paddings_single)
                    val icons = f.side.without(R.dimen.smartspace_padding_horizontal)
                    LockscreenElement(Notifications.AOD.Promoted, Modifier.padding(card, 0.dp, card, 4.dp))
                    LockscreenElement(Notifications.AOD.IconShelf, Modifier.padding(horizontal = icons))
                }
                // On top of the icons, so that nothing jumps while they turn into notifications. It only says how much
                // space there is; the notifications lie above all this and have their own margins.
                this@Column.AnimatedVisibility(viewModel.isNotificationStackActive) {
                    LockscreenElement(Notifications.Stack)
                }
            }
        }
    }

    /** The corner buttons and the text between them. Nothing here takes touches except for what can be seen. */
    @Composable
    private fun LockscreenScope<ContentScope>.Lower() {
        val host = LocalLockscreenHost.current
        val f = host.frame
        val clock = host.model.clock
        Box(Modifier.fillMaxSize().then(host.drawIn)) {
            LockscreenElement(Shortcuts.Start, Modifier.cornerButton(f, start = true, clock).unlessEdited(host.model))
            LockscreenElement(Shortcuts.End, Modifier.cornerButton(f, start = false, clock).unlessEdited(host.model))
            LockscreenElement(LockscreenElementKeys.IndicationArea, Modifier.betweenCornerButtons(f).fadeWithOthers())
        }
    }

    /**
     * Tells others where our parts are. It comes from the frame and not from the elements, because those move on the
     * always-on display.
     */
    @Composable
    private fun ReportLayout(system: LockscreenRootViewModel, frame: LockscreenFrame) {
        val burnIn = trackBurnInParameters(aodBurnInViewModel, { system.burnIn }, keyguardClockViewModel)
        val density = LocalDensity.current
        LaunchedEffect(burnIn.onSmallClockTopChanged, burnIn.onSmartspaceTopChanged, frame, density) {
            with(density) {
                burnIn.onSmallClockTopChanged(frame.clockTop.toPx())
                burnIn.onSmartspaceTopChanged(frame.lockY.toPx())
                // The wallpaper may have something to show in the space between these two.
                system.setSmallClockBottom((frame.listTop - frame.gap).toPx())
                system.setShortcutTop((frame.shortcutY - frame.shortcut / 2).toPx())
            }
        }
    }

    private fun LockscreenElementContext.forElements(system: LockscreenRootViewModel) =
        copy(
            // The layers with drawIn() move everything at once; both together would be too much.
            burnInAware = Modifier,
            burnInAwareClock = Modifier,
            // Applied to the whole upper region, and twice would make it fade twice as fast.
            nonAuthUI = Modifier,
            onElementPositioned = { key, bounds ->
                if (key == MediaCarousel) system.setMediaPlayerBottom(bounds.bottom)
            },
        )

    private fun Modifier.betweenCornerButtons(f: LockscreenFrame): Modifier {
        val side = f.shortcutInset + f.shortcut + 8.dp
        return offset(side, f.shortcutY - STATUS_HEIGHT / 2)
            .size((f.width - side * 2).coerceAtLeast(0.dp), STATUS_HEIGHT)
    }

    /** What is left of this margin if the content has the margin [own] itself. */
    @Composable
    private fun Dp.without(@DimenRes own: Int): Dp = (this - dimensionResource(own)).coerceAtLeast(0.dp)

    /** The icon of AOSP knows better where it belongs, for example on a phone without a sensor under the display. */
    private fun Modifier.placeAtSensor(sensor: IntRect) = layout { measurable, constraints ->
        val icon = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val left = icon[LockIconAlignmentLines.Left]
        val top = icon[LockIconAlignmentLines.Top]
        layout(icon.width, icon.height) {
            icon.place(
                if (left == AlignmentLine.Unspecified) sensor.left else left,
                if (top == AlignmentLine.Unspecified) sensor.top else top,
            )
        }
    }

    /** As in AOSP: once the bouncer is there, or, if it blurs what is behind it, the shade. */
    private fun BaseContentScope.isHidden(isBlurredBehindShade: Boolean): Boolean {
        val overlays = layoutState.currentOverlays
        return !layoutState.isTransitioning() &&
            (Overlays.Bouncer in overlays || isBlurredBehindShade && overlays.isNotEmpty())
    }
}
