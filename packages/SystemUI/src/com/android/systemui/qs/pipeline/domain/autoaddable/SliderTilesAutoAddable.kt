/*
 * Copyright (C) 2027 FundamentalOS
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

package com.android.systemui.qs.pipeline.domain.autoaddable

import com.android.systemui.qs.panels.shared.model.SliderTiles
import com.android.systemui.qs.pipeline.domain.model.AutoAddSignal
import com.android.systemui.qs.pipeline.domain.model.AutoAddTracking
import com.android.systemui.qs.pipeline.domain.model.AutoAddable
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Gives the sliders to those who have arranged their tiles before the sliders became tiles. Each is
 * only added once; whoever removes one does not get it back.
 *
 * Both go behind the first tile, which usually is a large one. The last one added at a position
 * comes first. They are added in the background, so it is not certain which one that is.
 */
class SliderTilesAutoAddable @Inject constructor() : AutoAddable {
    override fun autoAddSignal(userId: Int): Flow<AutoAddSignal> =
        flowOf(SliderTiles.Volume, SliderTiles.Brightness).map { AutoAddSignal.Add(it, POSITION) }

    override val autoAddTracking = AutoAddTracking.Always

    override val description = "SliderTilesAutoAddable"

    private companion object {
        const val POSITION = 1
    }
}
