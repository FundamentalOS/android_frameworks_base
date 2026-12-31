/*
 * Copyright (C) 2026-2027 FundamentalOS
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

package com.android.systemui.fundamental.buttons

import android.content.Context
import android.content.res.Resources
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.view.ViewConfiguration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.compose.animation.Expandable
import com.android.compose.animation.scene.ElementContentScope
import com.android.compose.animation.scene.ElementKey
import com.android.keyguard.logging.KeyguardQuickAffordancesLogger
import com.android.systemui.animation.Expandable
import com.android.systemui.common.shared.model.ContentDescription.Companion.loadContentDescription
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.fundamental.LocalLockscreenHost
import com.android.systemui.keyguard.data.quickaffordance.BuiltInKeyguardQuickAffordanceKeys as Keys
import com.android.systemui.keyguard.ui.viewmodel.KeyguardQuickAffordanceHapticViewModel
import com.android.systemui.keyguard.ui.viewmodel.KeyguardQuickAffordanceViewModel
import com.android.systemui.keyguard.ui.viewmodel.KeyguardQuickAffordancesCombinedViewModel
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys.Shortcuts
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementProvider
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.res.R
import com.android.systemui.shade.ShadeDisplayAware
import com.android.systemui.statusbar.KeyguardIndicationController
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import org.fundamentalos.lockscreen.CornerButton
import org.fundamentalos.lockscreen.part.CornerButtonFace
import org.fundamentalos.lockscreen.part.buttonSymbol
import org.fundamentalos.ui.interaction.HOLD_MILLIS
import org.fundamentalos.ui.material.Material

/**
 * The two buttons in the corners: the quick affordances of the system with our looks. What they are, whether they
 * may be shown and what they do is up to the system, see ShortcutElementProvider for its own version.
 */
@SysUISingleton
class CornerButtonElementProvider
@Inject
constructor(
    @ShadeDisplayAware private val context: Context,
    private val viewModel: KeyguardQuickAffordancesCombinedViewModel,
    private val hapticsFactory: KeyguardQuickAffordanceHapticViewModel.Factory,
    private val indicationController: KeyguardIndicationController,
    private val falsingManager: FalsingManager,
    private val logger: KeyguardQuickAffordancesLogger,
) : LockscreenElementProvider {
    override val elements: List<LockscreenElement> by lazy {
        listOf(Element(Shortcuts.Start, viewModel.startButton), Element(Shortcuts.End, viewModel.endButton))
    }

    private inner class Element(
        override val key: ElementKey,
        private val button: Flow<KeyguardQuickAffordanceViewModel>,
    ) : LockscreenElement {
        override val context = this@CornerButtonElementProvider.context
        override val source = ElementSource.VENDOR

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() = Button(button)
    }

    @Composable
    private fun Button(models: Flow<KeyguardQuickAffordanceViewModel>) {
        val current by models.collectAsStateWithLifecycle(HIDDEN)
        val haptics = remember { hapticsFactory.create() }
        // Once for each model: another call would make it forget that the button was held.
        LaunchedEffect(current) {
            haptics.updateActivatedHistory(current.isActivated)
            logger.logUpdate(current)
        }

        // The system takes a button away at once, for example when the phone goes to sleep. It stays here, without
        // doing anything, until it has faded.
        var last by remember { mutableStateOf<KeyguardQuickAffordanceViewModel?>(null) }
        if (current.isVisible) last = current
        val reveal =
            animateFloatAsState(
                if (current.isVisible) 1f else 0f,
                if (current.isVisible && !current.animateReveal) snap() else tween(FADE_MILLIS),
            )
        val isShown by remember { derivedStateOf { reveal.value > 0f } }
        val model = last?.takeIf { current.isVisible || isShown } ?: return
        val face = face(model) ?: return

        val scope = rememberCoroutineScope()
        val view = LocalView.current
        val press = remember(view) { Press(scope, view) }
        val expandable = remember { Expandable.empty() }
        val latest by rememberUpdatedState(current)

        fun trigger() {
            val key = latest.configKey ?: return
            haptics.onQuickAffordanceLongPress(latest.isActivated)
            latest.onClicked(KeyguardQuickAffordanceViewModel.OnClickedParameters(key, expandable, latest.slotId))
        }

        fun click() {
            if (!falsingManager.isFalseTap(FalsingManager.LOW_PENALTY)) trigger()
        }

        // The falsing manager is not asked here: if this happens often, it should begin to ignore touches.
        fun onTooShort() {
            haptics.onQuickAffordanceClick()
            press.shake()
            indicationController.showTransientIndication(R.string.keyguard_affordance_press_too_short)
            logger.logQuickAffordanceTapped(latest.configKey)
        }

        val isClickable = current.isVisible && current.isClickable
        val interactions = remember { MutableInteractionSource() }
        val touch =
            when {
                !isClickable -> Modifier // touches go to the lock screen behind it
                current.useLongPress ->
                    Modifier.pointerInput(press) {
                        detectHold(
                            press,
                            holdMillis = ::holdMillis,
                            onHold = {
                                if (!falsingManager.isFalseLongTap(FalsingManager.MODERATE_PENALTY)) trigger()
                            },
                            onTooShort = ::onTooShort,
                            onClick = ::click,
                        )
                    }
                // In a dock or with a mouse. This also takes the focus of a keyboard.
                else -> Modifier.clickable(interactions, indication = null, onClick = ::click)
            }
        LaunchedEffect(interactions, press) {
            interactions.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> press.grow()
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> press.shrink(finish = true)
                }
            }
        }
        val isFocused by interactions.collectIsFocusedAsState()

        // The root has placed and measured the button itself; the area for the finger reaches beyond that.
        val size = LocalLockscreenHost.current.frame.shortcut
        val action = if (isClickable) ::trigger else null
        Box(
            Modifier.requiredSize(size + TOUCH_MARGIN * 2)
                .graphicsLayer { alpha = reveal.value * if (model.isDimmed) DIMMED_ALPHA else 1f }
                .then(if (current.isVisible) semantics(model, face, action) else Modifier)
                .then(touch),
            Alignment.Center,
        ) {
            // Always as a modifier: the other implementation moves the content into another window during a launch,
            // where our material can not find out which part of the wallpaper lies behind it.
            Expandable(
                color = Color.Transparent,
                shape = CircleShape,
                modifier = Modifier.requiredSize(size),
                expandable = expandable,
                contentColor = Color.Unspecified,
                useModifierBasedImplementation = true,
            ) {
                CornerButtonFace(
                    face,
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            val scale = press.scale.value * if (model.isSelected) SELECTED_SCALE else 1f
                            scaleX = scale
                            scaleY = scale
                            translationX = press.shift.value.dp.toPx()
                        }
                        .then(if (isFocused) Modifier.border(2.dp, Material.SurfaceDim.ink, CircleShape) else Modifier),
                )
            }
        }
    }

    /** What to draw; null: nothing that could be drawn. */
    @Composable
    private fun face(model: KeyguardQuickAffordanceViewModel): CornerButton? {
        val context = LocalContext.current
        val id = model.id ?: return null
        val symbol = buttonSymbol(id)
        val icon = remember(model.icon, symbol, context) { if (symbol == null) model.icon.load(context) else null }
        if (symbol == null && icon == null) return null
        return CornerButton(id, model.icon.contentDescription?.loadContentDescription(context).orEmpty(), symbol, icon)
    }

    /** For TalkBack, which acts at once: nobody has to hold the button to be sure about it. */
    @Composable
    private fun semantics(
        model: KeyguardQuickAffordanceViewModel,
        face: CornerButton,
        onTrigger: (() -> Unit)?,
    ): Modifier {
        // Nothing on the button shows that it is on, so this has to be said.
        val state =
            when {
                model.id in SAY_THEIR_STATE -> null
                model.isActivated -> stringResource(R.string.switch_bar_on)
                model.id == Keys.FLASHLIGHT -> stringResource(R.string.switch_bar_off)
                else -> null
            }
        return Modifier.semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = face.label
            if (state != null) stateDescription = state
            if (model.isSelected) selected = true
            if (onTrigger != null) {
                onClick { onTrigger(); true }
                onLongClick { onTrigger(); true }
            }
        }
    }

    private companion object {
        val HIDDEN = KeyguardQuickAffordanceViewModel(slotId = "")
        /** Their descriptions change with the state, for example "Do Not Disturb is on". */
        val SAY_THEIR_STATE = setOf(Keys.DO_NOT_DISTURB, Keys.MUTE)

        val TOUCH_MARGIN = 5.dp
        const val FADE_MILLIS = 250
        // Only for previews, as in AOSP.
        const val DIMMED_ALPHA = .3f
        const val SELECTED_SCALE = 1.23f

        /** Without the slot, which comes first in the key. */
        val KeyguardQuickAffordanceViewModel.id: String?
            get() = configKey?.substringAfter("::")

        /** Ours, unless the user has asked for more time in the accessibility settings. */
        fun holdMillis(): Int =
            ViewConfiguration.getLongPressTimeout().let {
                if (it > ViewConfiguration.DEFAULT_LONG_PRESS_TIMEOUT) it else HOLD_MILLIS
            }

        fun Icon.load(context: Context): Drawable? =
            when (this) {
                is Icon.Loaded -> drawable
                is Icon.Resource ->
                    try {
                        // Animated ones go from the old state to the new one: only the end is of interest.
                        context.getDrawable(resId)?.mutate()?.also { (it as? Animatable)?.run { start(); stop() } }
                    } catch (_: Resources.NotFoundException) {
                        null
                    }
            }
    }
}
