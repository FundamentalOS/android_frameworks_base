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

package com.android.compose.snapshot

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import platform.test.compose.createComposeRule

@RunWith(AndroidJUnit4::class)
class ObserveReadsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun observeReads() {
        var state by mutableIntStateOf(0)
        var observedState = -1
        rule.setContent { ObserveReadsRoot { ObserveReads { observedState = state } } }
        assertThat(observedState).isEqualTo(0)

        state = 1
        rule.waitForIdle()
        assertThat(observedState).isEqualTo(1)

        state = 2
        rule.waitForIdle()
        assertThat(observedState).isEqualTo(2)
    }

    @Test
    fun nestedObserveReads_doesNotCrash_observedCorrectly() {
        var stateInner by mutableIntStateOf(0)
        var stateOuter by mutableIntStateOf(10)
        var observedStateInner = -1 to -1
        var observedStateOuter = -1
        rule.setContent {
            ObserveReadsRoot {
                ObserveReads {
                    observedStateOuter = stateOuter
                }
                ObserveReadsRoot {
                    ObserveReads {
                        observedStateInner = stateInner to stateOuter
                    }
                }
            }
        }
        assertThat(observedStateOuter).isEqualTo(10)
        assertThat(observedStateInner).isEqualTo(0 to 10)

        stateInner = 1
        rule.waitForIdle()
        assertThat(observedStateOuter).isEqualTo(10)
        assertThat(observedStateInner).isEqualTo(1 to 10)

        stateInner = 2
        stateOuter = 20
        rule.waitForIdle()
        assertThat(observedStateOuter).isEqualTo(20)
        assertThat(observedStateInner).isEqualTo(2 to 20)
    }

    @Test
    fun forgottenBeforeFirstRun_doesNotRun() {
        val dispatcher = QueueDispatcher()
        val composition = Composition(UnitApplier(), Recomposer(dispatcher))
        var runs = 0
        composition.setContent { ObserveReadsRoot { ObserveReads { runs++ } } }

        composition.dispose()
        dispatcher.runAll()

        assertThat(runs).isEqualTo(0)
    }

    @Test
    fun forgottenAfterInvalidation_doesNotRunAgain() {
        val dispatcher = QueueDispatcher()
        val composition = Composition(UnitApplier(), Recomposer(dispatcher))
        var state by mutableIntStateOf(0)
        val keptStates = mutableListOf<Int>()
        val removedStates = mutableListOf<Int>()
        val keptBlock: () -> Unit = { keptStates += state }
        val removedBlock: () -> Unit = { removedStates += state }
        fun content(showRemoved: Boolean): @Composable () -> Unit = {
            ObserveReadsRoot {
                ObserveReads(keptBlock)
                if (showRemoved) {
                    ObserveReads(removedBlock)
                }
            }
        }
        composition.setContent(content(showRemoved = true))
        dispatcher.runAll()
        assertThat(removedStates).containsExactly(0)

        // Invalidate both scopes, then forget one of them before the observer notifies them.
        state = 1
        Snapshot.sendApplyNotifications()
        composition.setContent(content(showRemoved = false))
        dispatcher.runAll()

        assertThat(keptStates).containsExactly(0, 1).inOrder()
        assertThat(removedStates).containsExactly(0)
        composition.dispose()
    }

    /** Runs what was dispatched only when [runAll] is called. */
    private class QueueDispatcher : CoroutineDispatcher() {
        private val queue = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            queue.addLast(block)
        }

        fun runAll() {
            while (queue.isNotEmpty()) queue.removeFirst().run()
        }
    }

    private class UnitApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) {}

        override fun insertBottomUp(index: Int, instance: Unit) {}

        override fun remove(index: Int, count: Int) {}

        override fun move(from: Int, to: Int, count: Int) {}

        override fun onClear() {}
    }
}
