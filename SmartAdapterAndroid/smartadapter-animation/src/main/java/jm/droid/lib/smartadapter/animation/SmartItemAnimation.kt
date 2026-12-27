/*
 * Copyright 2026 The Jmdroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package jm.droid.lib.smartadapter.animation

import android.animation.Animator
import android.animation.ObjectAnimator
import android.view.View
import androidx.core.view.ViewCompat

fun interface SmartItemAnimation {
    fun createAnimators(view: View): List<Animator>
}

object SmartItemAnimations {
    @JvmStatic
    fun fadeIn(): SmartItemAnimation = SmartItemAnimation { view ->
        listOf(ObjectAnimator.ofFloat(view, View.ALPHA, 0f, 1f))
    }

    @JvmStatic
    @JvmOverloads
    fun slideFromBottom(distanceDp: Float = 24f): SmartItemAnimation = SmartItemAnimation { view ->
        val distance = distanceDp * view.resources.displayMetrics.density
        listOf(ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, distance, 0f))
    }

    @JvmStatic
    @JvmOverloads
    fun slideFromStart(distanceDp: Float = 24f): SmartItemAnimation = SmartItemAnimation { view ->
        val direction = if (
            ViewCompat.getLayoutDirection(view) == ViewCompat.LAYOUT_DIRECTION_RTL
        ) {
            1f
        } else {
            -1f
        }
        val distance = distanceDp * view.resources.displayMetrics.density * direction
        listOf(ObjectAnimator.ofFloat(view, View.TRANSLATION_X, distance, 0f))
    }

    @JvmStatic
    @JvmOverloads
    fun scaleIn(startScale: Float = 0.8f): SmartItemAnimation = SmartItemAnimation { view ->
        listOf(
            ObjectAnimator.ofFloat(view, View.SCALE_X, startScale, 1f),
            ObjectAnimator.ofFloat(view, View.SCALE_Y, startScale, 1f),
            ObjectAnimator.ofFloat(view, View.ALPHA, 0f, 1f),
        )
    }
}
