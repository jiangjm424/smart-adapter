/*
 * Copyright 2022 The Jmdroid Project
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

package jm.droid.lib.smartadapter.core

import android.animation.Animator
import android.animation.Animator.AnimatorListener
import android.animation.ValueAnimator.AnimatorUpdateListener
import android.annotation.SuppressLint
import android.view.View
import android.view.ViewPropertyAnimator
import android.view.animation.Interpolator
import androidx.annotation.MainThread
import jm.droid.lib.smartadapter.R
import java.lang.ref.WeakReference

@MainThread
fun View.animateX(): ViewPropertyAnimatorX {
    val a = getTag(R.id.tag_view_animator_x) as? ViewPropertyAnimatorX
    if (a != null) {
        return a
    }
    val an = ViewPropertyAnimatorX(this)
    setTag(R.id.tag_view_animator_x, an)
    return an
}

class ViewPropertyAnimatorX(view: View) {
    private val viewRef: WeakReference<View> = WeakReference(view)
    private var updateListener: AnimatorUpdateListener? = null
    private var listener: AnimatorListener? = null

    private val updateListenerInternal = AnimatorUpdateListener {
        updateListener?.onAnimationUpdate(it)
        if (widthProp == null && heightProp == null) return@AnimatorUpdateListener
        val fraction = it.animatedFraction
        viewRef.get()?.apply {
            val params = layoutParams
            widthProp?.let { prop ->
                val w = prop.s + fraction * prop.by
                params.width = w.toInt()
            }
            heightProp?.let { prop ->
                val h = prop.s + fraction * prop.by
                params.height = h.toInt()
            }
            layoutParams = params
        }
    }
    private val listenerInternal = object : AnimatorListener {
        override fun onAnimationStart(animation: Animator) {
            listener?.onAnimationStart(animation)
        }

        override fun onAnimationEnd(animation: Animator) {
            listener?.onAnimationEnd(animation)
        }

        override fun onAnimationCancel(animation: Animator) {
            listener?.onAnimationCancel(animation)
        }

        override fun onAnimationRepeat(animation: Animator) {
            listener?.onAnimationRepeat(animation)
        }
    }

    private var widthProp: ViewProp? = null
    private var heightProp: ViewProp? = null

    init {
        view.animate().setListener(listenerInternal)
        view.animate().setUpdateListener(updateListenerInternal)
    }

    /**
     * Sets the duration for the underlying animator that animates the requested properties.
     * By default, the animator uses the default value for ValueAnimator. Calling this method
     * will cause the declared value to be used instead.
     *
     * @param value The length of ensuing property animations, in milliseconds. The value
     * cannot be negative.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun setDuration(value: Long): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().duration = value
        }
        return this
    }

    fun w(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            val w = width.toFloat()
            widthProp = ViewProp(WIDTH, w, value - w)
        }
        return this
    }

    fun wBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            val w = width.toFloat()
            widthProp = ViewProp(WIDTH, w, value)
        }
        return this
    }

    fun h(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            val h = height.toFloat()
            heightProp = ViewProp(HEIGHT, h, value - h)
        }
        return this
    }

    fun hBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            val h = height.toFloat()
            heightProp = ViewProp(HEIGHT, h, value)
        }
        return this
    }

    /**
     * This method will cause the View's `alpha` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun alpha(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().alpha(value)
        }
        return this
    }

    /**
     * This method will cause the View's `alpha` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun alphaBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().alphaBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `translationX` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun translationX(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().translationX(value)
        }
        return this
    }

    /**
     * This method will cause the View's `translationY` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun translationY(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().translationY(value)
        }
        return this
    }

    /**
     * Specifies an action to take place when the next animation ends. The action is only
     * run if the animation ends normally; if the ViewPropertyAnimator is canceled during
     * that animation, the runnable will not run.
     * This method, along with [.withStartAction], is intended to help facilitate
     * choreographing ViewPropertyAnimator animations with other animations or actions
     * in the application.
     *
     *
     * For example, the following code animates a view to x=200 and then back to 0:
     * <pre>
     * Runnable endAction = new Runnable() {
     * public void run() {
     * view.animate().x(0);
     * }
     * };
     * view.animate().x(200).withEndAction(endAction);
     </pre> *
     *
     * @param runnable The action to run when the next animation ends.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun withEndAction(runnable: Runnable): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            Api16Impl.withEndAction(animate(), runnable)
        }
        return this
    }

    /**
     * Returns the current duration of property animations. If the duration was set on this
     * object, that value is returned. Otherwise, the default value of the underlying Animator
     * is returned.
     *
     * @see .setDuration
     * @return The duration of animations, in milliseconds.
     */
    val duration: Long
        get() {
            return viewRef.get()?.animate()?.duration ?: 0
        }

    /**
     * Sets the interpolator for the underlying animator that animates the requested properties.
     * By default, the animator uses the default interpolator for ValueAnimator. Calling this method
     * will cause the declared object to be used instead.
     *
     * @param value The TimeInterpolator to be used for ensuing property animations.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun setInterpolator(value: Interpolator?): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().interpolator = value
        }
        return this
    }

    /**
     * Returns the timing interpolator that this animation uses.
     *
     * @return The timing interpolator for this animation.
     */
    val interpolator: Interpolator?
        get() {
            viewRef.get()?.apply {
                return Api18Impl.getInterpolator(animate())
            }
            return null
        }

    /**
     * Sets the startDelay for the underlying animator that animates the requested properties.
     * By default, the animator uses the default value for ValueAnimator. Calling this method
     * will cause the declared value to be used instead.
     *
     * @param value The delay of ensuing property animations, in milliseconds. The value
     * cannot be negative.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun setStartDelay(value: Long): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().startDelay = value
        }
        return this
    }

    /**
     * Returns the current startDelay of property animations. If the startDelay was set on this
     * object, that value is returned. Otherwise, the default value of the underlying Animator
     * is returned.
     *
     * @see .setStartDelay
     * @return The startDelay of animations, in milliseconds.
     */
    val startDelay: Long
        get() {
            return viewRef.get()?.animate()?.startDelay ?: 0
        }

    /**
     * This method will cause the View's `rotation` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun rotation(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().rotation(value)
        }
        return this
    }

    /**
     * This method will cause the View's `rotation` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun rotationBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().rotationBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `rotationX` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun rotationX(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().rotationX(value)
        }
        return this
    }

    /**
     * This method will cause the View's `rotationX` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun rotationXBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().rotationXBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `rotationY` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun rotationY(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().rotationY(value)
        }
        return this
    }

    /**
     * This method will cause the View's `rotationY` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun rotationYBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().rotationYBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `scaleX` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun scaleX(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().scaleX(value)
        }
        return this
    }

    /**
     * This method will cause the View's `scaleX` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun scaleXBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().scaleXBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `scaleY` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun scaleY(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().scaleY(value)
        }
        return this
    }

    /**
     * This method will cause the View's `scaleY` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun scaleYBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().scaleYBy(value)
        }
        return this
    }

    /**
     * Cancels all property animations that are currently running or pending.
     */
    fun cancel() {
        viewRef.get()?.apply {
            animate().cancel()
        }
    }

    /**
     * This method will cause the View's `x` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun x(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().x(value)
        }
        return this
    }

    /**
     * This method will cause the View's `x` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun xBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().xBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `y` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The value to be animated to.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun y(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().y(value)
        }
        return this
    }

    /**
     * This method will cause the View's `y` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun yBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().yBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `translationX` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun translationXBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().translationXBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `translationY` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun translationYBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            animate().translationYBy(value)
        }
        return this
    }

    /**
     * This method will cause the View's `translationZ` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     *
     * Prior to API 21, this method will do nothing.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun translationZBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            Api21Impl.translationZBy(animate(), value)
        }
        return this
    }

    /**
     * This method will cause the View's `translationZ` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     *
     * Prior to API 21, this method will do nothing.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun translationZ(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            Api21Impl.translationZ(animate(), value)
        }
        return this
    }

    /**
     * This method will cause the View's `z` property to be animated to the
     * specified value. Animations already running on the property will be canceled.
     *
     *
     * Prior to API 21, this method will do nothing.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun z(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            Api21Impl.z(animate(), value)
        }
        return this
    }

    /**
     * This method will cause the View's `z` property to be animated by the
     * specified value. Animations already running on the property will be canceled.
     *
     *
     * Prior to API 21, this method will do nothing.
     *
     * @param value The amount to be animated by, as an offset from the current value.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun zBy(value: Float): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            Api21Impl.zBy(animate(), value)
        }
        return this
    }

    /**
     * Starts the currently pending property animations immediately. Calling `start()`
     * is optional because all animations start automatically at the next opportunity. However,
     * if the animations are needed to start immediately and synchronously (not at the time when
     * the next event is processed by the hierarchy, which is when the animations would begin
     * otherwise), then this method can be used.
     */
    fun start() {
        viewRef.get()?.apply {
            animate().start()
        }
    }

    /**
     * The View associated with this ViewPropertyAnimator will have its
     * [layer type][View.setLayerType] set to
     * [View.LAYER_TYPE_HARDWARE] for the duration of the next animation.
     * As stated in the documentation for [View.LAYER_TYPE_HARDWARE],
     * the actual type of layer used internally depends on the runtime situation of the
     * view. If the activity and this view are hardware-accelerated, then the layer will be
     * accelerated as well. If the activity or the view is not accelerated, then the layer will
     * effectively be the same as [View.LAYER_TYPE_SOFTWARE].
     *
     *
     * This state is not persistent, either on the View or on this ViewPropertyAnimator: the
     * layer type of the View will be restored when the animation ends to what it was when this
     * method was called, and this setting on ViewPropertyAnimator is only valid for the next
     * animation. Note that calling this method and then independently setting the layer type of
     * the View (by a direct call to
     * [View.setLayerType]) will result in some
     * inconsistency, including having the layer type restored to its pre-withLayer()
     * value when the animation ends.
     *
     * @see View.setLayerType
     * @return This object, allowing calls to methods in this class to be chained.
     */
    @SuppressLint("WrongConstant")
    fun withLayer(): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            Api16Impl.withLayer(animate())
        }
        return this
    }

    /**
     * Specifies an action to take place when the next animation runs. If there is a
     * [startDelay][.setStartDelay] set on this ViewPropertyAnimator, then the
     * action will run after that startDelay expires, when the actual animation begins.
     * This method, along with [.withEndAction], is intended to help facilitate
     * choreographing ViewPropertyAnimator animations with other animations or actions
     * in the application.
     *
     * @param runnable The action to run when the next animation starts.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun withStartAction(runnable: Runnable): ViewPropertyAnimatorX {
        viewRef.get()?.apply {
            Api16Impl.withStartAction(animate(), runnable)
        }
        return this
    }

    /**
     * Sets a listener for events in the underlying Animators that run the property
     * animations.
     *
     * @param listener The listener to be called with AnimatorListener events. A value of
     * `null` removes any existing listener.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun setListener(
        listener: AnimatorListener?,
    ): ViewPropertyAnimatorX {
        this.listener = listener
        return this
    }

    /**
     * Sets a listener for update events in the underlying Animator that runs
     * the property animations.
     *
     *
     * Prior to API 19, this method will do nothing.
     *
     * @param listener The listener to be called with update events. A value of
     * `null` removes any existing listener.
     * @return This object, allowing calls to methods in this class to be chained.
     */
    fun setUpdateListener(
        listener: AnimatorUpdateListener?,
    ): ViewPropertyAnimatorX {
        this.updateListener = listener
        return this
    }

    internal object Api16Impl {
        fun withEndAction(
            viewPropertyAnimator: ViewPropertyAnimator,
            runnable: Runnable?,
        ): ViewPropertyAnimator {
            return viewPropertyAnimator.withEndAction(runnable)
        }

        fun withLayer(viewPropertyAnimator: ViewPropertyAnimator): ViewPropertyAnimator {
            return viewPropertyAnimator.withLayer()
        }

        fun withStartAction(
            viewPropertyAnimator: ViewPropertyAnimator,
            runnable: Runnable?,
        ): ViewPropertyAnimator {
            return viewPropertyAnimator.withStartAction(runnable)
        }
    }

    internal object Api18Impl {
        fun getInterpolator(viewPropertyAnimator: ViewPropertyAnimator): Interpolator? {
            return viewPropertyAnimator.interpolator as Interpolator?
        }
    }

    internal object Api21Impl {
        fun translationZBy(
            viewPropertyAnimator: ViewPropertyAnimator,
            value: Float,
        ): ViewPropertyAnimator {
            return viewPropertyAnimator.translationZBy(value)
        }

        fun translationZ(
            viewPropertyAnimator: ViewPropertyAnimator,
            value: Float,
        ): ViewPropertyAnimator {
            return viewPropertyAnimator.translationZ(value)
        }

        fun z(viewPropertyAnimator: ViewPropertyAnimator, value: Float): ViewPropertyAnimator {
            return viewPropertyAnimator.z(value)
        }

        fun zBy(viewPropertyAnimator: ViewPropertyAnimator, value: Float): ViewPropertyAnimator {
            return viewPropertyAnimator.zBy(value)
        }
    }

    internal object Api19Impl {
        fun setUpdateListener(
            viewPropertyAnimator: ViewPropertyAnimator,
            listener: AnimatorUpdateListener?,
        ): ViewPropertyAnimator {
            return viewPropertyAnimator.setUpdateListener(listener)
        }
    }

    private class ViewProp(val name: Int, val s: Float, val by: Float)
    companion object {
        private const val WIDTH = 0x1000
        private const val HEIGHT = 0x2000
    }
}
